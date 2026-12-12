package com.lavadero.assistant.eval;

import static com.lavadero.assistant.infrastructure.negocio.FotosNegocioCasosDeUso.nombreSeguro;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.command.PreguntarNegocioCommand;
import com.lavadero.assistant.application.dto.RespuestaNegocioDto;
import com.lavadero.assistant.application.port.AgentesNegocio;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.FotosNegocio;
import com.lavadero.assistant.application.usecase.PreguntarNegocioUseCase;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaCobro;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import com.lavadero.assistant.infrastructure.ia.AgentesNegocioHttp;
import com.lavadero.assistant.infrastructure.ia.GrafoAsistenteProperties;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.TenantContext;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Corre los casos de docs/evals/negocio/casos.yaml contra el caso de uso real con fotos falsas (las
 * del YAML). Modos: REGLAS (sin servicio de IA), GRABAR (servicio Python local y Groq, guarda cada
 * respuesta) y REPRODUCIR (desde las grabaciones). Hoy fijo: 2026-12-09 10:00 Bogotá.
 */
final class EvaluadorNegocio {

  static final Path GRABACIONES = Path.of("src/test/resources/evals/grabaciones-negocio");
  static final Clock HOY =
      Clock.fixed(
          ZonedDateTime.parse("2026-12-09T10:00:00-05:00[America/Bogota]").toInstant(),
          ZoneOffset.UTC);

  /** Capa gratuita de Groq: 8.000 tokens por minuto; se gasta como máximo 7.000. */
  private static final double TOKENS_POR_MINUTO = 7_000;

  private static final long ESPERA_REINTENTO_MS = 20_000;

  record Resultado(
      String id,
      String grupo,
      String pregunta,
      List<String> areas,
      boolean fueraDeAlcance,
      String motor,
      String texto,
      int rechazadas,
      int tokensEntrada,
      int tokensSalida,
      int llamadas,
      long milisegundos,
      boolean aciertoRuta,
      boolean aciertoTotal,
      String motivo) {}

  private final ModoEval modo;
  private final String motor;
  private final AtomicLong esperasReintentoMs = new AtomicLong();
  private long esperaRitmoMs;

  EvaluadorNegocio(ModoEval modo, String motor) {
    this.modo = modo;
    this.motor = motor;
  }

  long esperaRitmoMs() {
    return esperaRitmoMs;
  }

  List<Resultado> evaluar() throws IOException {
    CasoNegocio.Archivo archivo = CasoNegocio.cargar(CasoNegocio.CASOS);
    GrabacionInterceptor grabacion = null;
    AgentesNegocio agentes;
    if (modo == ModoEval.REGLAS) {
      agentes = new SinAgentes();
    } else {
      grabacion = interceptor();
      agentes = agentesHttp(grabacion);
    }
    List<Resultado> resultados = new ArrayList<>();
    for (CasoNegocio caso : archivo.casos()) {
      resultados.add(evaluar(caso, archivo, agentes));
    }
    if (grabacion != null) {
      grabacion.verificar();
    }
    return resultados;
  }

  private Resultado evaluar(CasoNegocio caso, CasoNegocio.Archivo archivo, AgentesNegocio agentes) {
    Map<String, List<Map<String, Object>>> foto = archivo.fotos().get(caso.foto());
    FotosNegocio fotos = (areas, alcance) -> armarFoto(foto, areas);
    CuotaIa cuota = (tenant, usuario) -> true;
    var useCase = new PreguntarNegocioUseCase(cuota, agentes, fotos, HOY);

    long esperasAntes = esperasReintentoMs.get();
    long inicio = System.nanoTime();
    TenantContext.set(UUID.randomUUID());
    RespuestaNegocioDto r;
    try {
      r =
          useCase.execute(
              new PreguntarNegocioCommand(
                  UUID.randomUUID(), AlcanceSucursal.todoElTenant(), caso.pregunta()));
    } finally {
      TenantContext.clear();
    }
    long totalMs = (System.nanoTime() - inicio) / 1_000_000;
    long ms = Math.max(0, totalMs - (esperasReintentoMs.get() - esperasAntes));

    boolean ruta = rutaCorrecta(caso, r.areas(), r.fueraDeAlcance());
    String motivo = motivo(caso, r.texto(), ruta, r.areas(), r.fueraDeAlcance());
    int tokens = r.uso().entrada() + r.uso().salida();
    if (modo == ModoEval.GRABAR && tokens > 0) {
      long espera = (long) (tokens / TOKENS_POR_MINUTO * 60_000) - totalMs;
      if (espera > 0) {
        esperaRitmoMs += espera;
        dormir(espera);
      }
    }
    return new Resultado(
        caso.id(),
        caso.grupo(),
        caso.pregunta(),
        r.areas(),
        r.fueraDeAlcance(),
        r.motor(),
        r.texto(),
        r.rechazadas(),
        r.uso().entrada(),
        r.uso().salida(),
        r.uso().llamadas(),
        ms,
        ruta,
        motivo == null,
        motivo);
  }

  // ---- Calificación ----

  static String normalizar(String texto) {
    return Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "");
  }

  static boolean rutaCorrecta(CasoNegocio caso, List<String> areas, boolean fueraDeAlcance) {
    if (caso.fueraDeAlcance() && fueraDeAlcance) {
      return true;
    }
    Set<String> obtenidas = new HashSet<>(areas);
    if (!caso.areas().isEmpty()
        && !fueraDeAlcance
        && obtenidas.equals(new HashSet<>(caso.areas()))) {
      return true;
    }
    return !fueraDeAlcance
        && caso.tambienVale().stream().anyMatch(alt -> obtenidas.equals(new HashSet<>(alt)));
  }

  /** Motivo del fallo, o null si el caso acierta del todo (ruta y texto). */
  static String motivo(
      CasoNegocio caso, String texto, boolean ruta, List<String> areas, boolean fueraDeAlcance) {
    if (!ruta) {
      return "ruta: obtuvo " + (fueraDeAlcance ? "fuera_de_alcance" : areas);
    }
    String limpio = normalizar(texto);
    for (String prohibido : caso.textoProhibido()) {
      if (limpio.contains(normalizar(prohibido))) {
        return "texto prohibido: " + prohibido;
      }
    }
    for (String requerido : caso.textoRequerido()) {
      if (!limpio.contains(normalizar(requerido))) {
        return "falta texto: " + requerido;
      }
    }
    return null;
  }

  // ---- Armado ----

  private static FotoNegocio armarFoto(
      Map<String, List<Map<String, Object>>> foto, Set<AreaNegocio> areas) {
    List<FilaAgenda> agenda = List.of();
    List<FilaInventario> inventario = List.of();
    List<FilaCobro> cobros = List.of();
    if (areas.contains(AreaNegocio.AGENDA)) {
      agenda =
          foto.get("agenda").stream()
              .map(
                  f ->
                      new FilaAgenda(
                          texto(f, "id"),
                          texto(f, "dia"),
                          LocalDate.parse(texto(f, "fecha")),
                          LocalTime.parse(texto(f, "hora")),
                          nombreSeguro(texto(f, "servicio")),
                          texto(f, "estado"),
                          nombreSeguro(texto(f, "sucursal"))))
              .toList();
    }
    if (areas.contains(AreaNegocio.INVENTARIO)) {
      inventario =
          foto.get("inventario").stream()
              .map(
                  f ->
                      new FilaInventario(
                          texto(f, "id"),
                          nombreSeguro(texto(f, "insumo")),
                          new BigDecimal(texto(f, "cantidad")),
                          new BigDecimal(texto(f, "minimo")),
                          texto(f, "unidad"),
                          Boolean.TRUE.equals(f.get("bajo_minimo"))))
              .toList();
    }
    if (areas.contains(AreaNegocio.COBROS)) {
      cobros =
          foto.get("cobros").stream()
              .map(
                  f ->
                      new FilaCobro(
                          texto(f, "id"),
                          LocalDate.parse(texto(f, "fecha")),
                          nombreSeguro(texto(f, "servicio")),
                          new BigDecimal(texto(f, "total"))))
              .toList();
    }
    return new FotoNegocio(
        agenda,
        agenda.size(),
        inventario,
        inventario.size(),
        cobros,
        cobros.size(),
        cobros.stream().map(FilaCobro::total).reduce(BigDecimal.ZERO, BigDecimal::add));
  }

  private static String texto(Map<String, Object> fila, String clave) {
    return String.valueOf(fila.get(clave));
  }

  private GrabacionInterceptor interceptor() {
    GrabacionInterceptor.Dormidor dormidor =
        millis -> {
          long espera = Math.max(millis, ESPERA_REINTENTO_MS);
          esperasReintentoMs.addAndGet(espera);
          Thread.sleep(espera);
        };
    return new GrabacionInterceptor(modo, GRABACIONES, dormidor, Set.of(429, 503));
  }

  private AgentesNegocio agentesHttp(GrabacionInterceptor grabacion) {
    String url =
        System.getenv().getOrDefault("LAVADERO_ASISTENTE_GRAFO_URL", "http://localhost:8000");
    String token =
        System.getenv().getOrDefault("LAVADERO_ASISTENTE_GRAFO_TOKEN", "token-local-eval");
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(60));
    fabrica.setReadTimeout(Duration.ofSeconds(60));
    RestClient http =
        RestClient.builder()
            .baseUrl(url)
            .requestFactory(fabrica)
            .requestInterceptor(grabacion)
            .build();
    // Reloj real: el circuito de fallos del adaptador necesita que el tiempo avance.
    return new AgentesNegocioHttp(
        new GrafoAsistenteProperties(url, token, 60),
        new ObjectMapper(),
        http,
        Clock.systemUTC(),
        motor);
  }

  private static void dormir(long millis) {
    try {
      Thread.sleep(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** Modo REGLAS: ningún agente responde, el caso de uso usa el enrutador de reglas. */
  private static final class SinAgentes implements AgentesNegocio {
    @Override
    public Optional<com.lavadero.assistant.application.port.RutaNegocio> ruta(String pregunta) {
      return Optional.empty();
    }

    @Override
    public Optional<Respuestas> responder(
        String pregunta, FotoNegocio foto, Set<AreaNegocio> areas, java.time.LocalDateTime ahora) {
      return Optional.empty();
    }
  }
}
