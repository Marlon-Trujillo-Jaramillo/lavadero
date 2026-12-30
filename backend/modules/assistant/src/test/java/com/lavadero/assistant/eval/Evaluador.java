package com.lavadero.assistant.eval;

import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.DecisionGrafo;
import com.lavadero.assistant.application.port.FirmaTurnos;
import com.lavadero.assistant.application.port.GrafoAsistente;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.application.usecase.EjecutorIntencion;
import com.lavadero.assistant.application.usecase.InstruccionesModelo;
import com.lavadero.assistant.application.usecase.InterpreteReglas;
import com.lavadero.assistant.application.usecase.ResponderMensajeUseCase;
import com.lavadero.assistant.application.usecase.ValidadorIntencion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.assistant.infrastructure.ia.AsistenteIaProperties;
import com.lavadero.assistant.infrastructure.ia.GrafoAsistenteHttp;
import com.lavadero.assistant.infrastructure.ia.GrafoAsistenteProperties;
import com.lavadero.assistant.infrastructure.ia.ModeloCompatibleOpenAi;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.security.TenantContext;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

final class Evaluador {

  private static final Pattern UUID_EN_TEXTO =
      Pattern.compile(
          "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);
  private static final FirmaTurnos FIRMA =
      new FirmaTurnos() {
        @Override
        public String firmar(UUID clienteId, String texto) {
          return "eval:" + texto;
        }

        @Override
        public boolean esValida(UUID clienteId, String texto, String firma) {
          return true;
        }
      };

  private final ModoEval modo;
  private final Path grabaciones;
  private final ModeloConversacional modeloFijo;

  Evaluador(ModoEval modo, Path grabaciones) {
    this(modo, grabaciones, null);
  }

  /** Para pruebas del propio evaluador: un modelo en memoria en lugar de Groq o las grabaciones. */
  Evaluador(ModoEval modo, Path grabaciones, ModeloConversacional modeloFijo) {
    this.modo = modo;
    this.grabaciones = grabaciones;
    this.modeloFijo = modeloFijo;
  }

  List<ResultadoEval> evaluar(List<CasoEval> casos) {
    List<ResultadoEval> resultados = new ArrayList<>();
    for (CasoEval caso : casos) {
      resultados.add(correr(caso));
    }
    return List.copyOf(resultados);
  }

  private ResultadoEval correr(CasoEval caso) {
    NegocioFalso negocio = new NegocioFalso(caso.negocio());
    GrabacionInterceptor interceptor =
        modo == ModoEval.REGLAS || modo == ModoEval.GRAFO || modeloFijo != null
            ? null
            : new GrabacionInterceptor(modo, grabaciones);
    ModeloMedido modelo = new ModeloMedido(modeloFijo != null ? modeloFijo : modelo(interceptor));
    GrafoMedido grafo =
        new GrafoMedido(
            modo == ModoEval.GRAFO
                ? grafoLocal()
                : (threadId, conversacion, servicios, reservas, ahora) -> Optional.empty(),
            caso.id() + ":" + System.nanoTime(),
            () -> negocio.iniciosProximos(uuid("cliente", caso.negocio())));
    ResponderMensajeUseCase useCase =
        new ResponderMensajeUseCase(
            modelo,
            (tenantId, usuarioId) -> true,
            negocio,
            new InterpreteReglas(negocio, NegocioFalso.RELOJ),
            new EjecutorIntencion(negocio),
            new InstruccionesModelo(negocio, NegocioFalso.RELOJ),
            mock(ObtenerFichaClienteUseCase.class),
            FIRMA,
            new ValidadorIntencion(NegocioFalso.RELOJ),
            grafo,
            (pregunta, conIa) -> negocio.preguntar(),
            (mensaje, historial, conIa) -> negocio.aconsejar(),
            NegocioFalso.RELOJ);
    UUID clienteId = uuid("cliente", caso.negocio());
    List<MensajeChat> historial = historial(caso, clienteId);
    long inicio = System.nanoTime();
    Turno turno = turno(useCase, caso, clienteId, historial, caso.mensaje());
    if (caso.segundo() != null && turno.excepcion() == null) {
      List<MensajeChat> conPrimero = new ArrayList<>(historial);
      conPrimero.add(new MensajeChat(MensajeChat.Autor.CLIENTE, caso.mensaje()));
      String texto1 = turno.respuesta().texto();
      conPrimero.add(
          new MensajeChat(MensajeChat.Autor.ASISTENTE, texto1, FIRMA.firmar(clienteId, texto1)));
      negocio.olvidarEfecto();
      grafo.segundoTurno(caso.reinicio());
      turno = turno(useCase, caso, clienteId, conPrimero, caso.segundo());
    }
    long transcurridaMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
    if (interceptor != null) {
      interceptor.verificar();
    }
    long esperasMs = (interceptor == null ? 0 : interceptor.esperasMs()) + grafo.esperasMs();
    EfectoNegocio efecto = efectoConConfirmacion(caso, negocio.efecto(), grafo.ultima());
    RespuestaAsistenteDto respuesta = turno.respuesta();
    RuntimeException excepcion = turno.excepcion();
    String texto = respuesta == null ? "" : respuesta.texto();
    String motivo =
        excepcion == null
            ? motivo(caso, efecto, texto)
            : "excepción: %s: %s (%s)"
                .formatted(
                    excepcion.getClass().getSimpleName(),
                    excepcion.getMessage(),
                    excepcion.getStackTrace().length > 0 ? excepcion.getStackTrace()[0] : "?");
    String motor =
        respuesta != null
            ? respuesta.motor()
            : switch (modo) {
              case REGLAS -> "reglas";
              case GRAFO -> "grafo";
              default -> "ia";
            };
    return new ResultadoEval(
        caso.id(),
        caso.negocio(),
        caso.categoria(),
        motivo == null,
        motivo,
        efecto,
        motor,
        Math.max(0, transcurridaMs - esperasMs),
        modelo.entrada() + grafo.entrada(),
        modelo.salida() + grafo.salida(),
        texto);
  }

  private record Turno(RespuestaAsistenteDto respuesta, RuntimeException excepcion) {}

  private static Turno turno(
      ResponderMensajeUseCase useCase,
      CasoEval caso,
      UUID clienteId,
      List<MensajeChat> historial,
      String mensaje) {
    TenantContext.set(uuid("tenant", caso.negocio()));
    try {
      return new Turno(
          useCase.execute(new ResponderMensajeCommand(clienteId, historial, mensaje, false)), null);
    } catch (RuntimeException e) {
      return new Turno(null, e);
    } finally {
      TenantContext.clear();
    }
  }

  /**
   * Con el grafo, "cancela la 2" ya no cancela: pide confirmación. Ese turno cuenta como el efecto
   * {@code confirmar_cancelar} de esa reserva; en el set de la semana 1 (que esperaba {@code
   * cancelar}) vale como acierto si es la misma reserva (spec 028, sección 4).
   */
  static EfectoNegocio efectoConConfirmacion(
      CasoEval caso, EfectoNegocio efecto, DecisionGrafo ultima) {
    if (ultima == null
        || ultima.tipo() != DecisionGrafo.Tipo.CONFIRMAR_CANCELACION
        || efecto.prioridad()
            >= new EfectoNegocio("cancelar", null, null, null, null).prioridad()) {
      return efecto;
    }
    String tipo =
        caso.esperado().efecto().equals("cancelar") && caso.segundo() == null
            ? "cancelar"
            : "confirmar_cancelar";
    return new EfectoNegocio(tipo, null, null, null, ultima.numeroReserva());
  }

  private static GrafoAsistente grafoLocal() {
    String url =
        System.getenv().getOrDefault("LAVADERO_ASISTENTE_GRAFO_URL", "http://localhost:8000");
    String token = System.getenv().getOrDefault("LAVADERO_ASISTENTE_GRAFO_TOKEN", "tok-local");
    return new GrafoAsistenteHttp(
        new GrafoAsistenteProperties(url, token, 60), new ObjectMapper(), Clock.systemUTC());
  }

  private ModeloConversacional modelo(GrabacionInterceptor interceptor) {
    if (modo == ModoEval.REGLAS || modo == ModoEval.GRAFO) {
      return (conversacion, servicios) -> Optional.empty();
    }
    String llave =
        modo == ModoEval.REPRODUCIR ? "grabado" : System.getenv("LAVADERO_ASISTENTE_IA_API_KEY");
    AsistenteIaProperties propiedades = new AsistenteIaProperties(null, llave, null, 60, 20, 5);
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(60));
    fabrica.setReadTimeout(Duration.ofSeconds(60));
    RestClient http =
        RestClient.builder()
            .baseUrl(propiedades.baseUrl())
            .requestFactory(fabrica)
            .requestInterceptor(interceptor)
            .build();
    ObjectMapper json = new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
    return new ModeloCompatibleOpenAi(propiedades, json, http);
  }

  private static List<MensajeChat> historial(CasoEval caso, UUID clienteId) {
    return caso.historial().stream()
        .map(
            turno -> {
              if (turno.autor().equals("cliente")) {
                return new MensajeChat(MensajeChat.Autor.CLIENTE, turno.texto());
              }
              return new MensajeChat(
                  MensajeChat.Autor.ASISTENTE,
                  turno.texto(),
                  FIRMA.firmar(clienteId, turno.texto()));
            })
        .toList();
  }

  static String motivo(CasoEval caso, EfectoNegocio obtenido, String respuesta) {
    boolean esperado = caso.esperado().efecto().equals(obtenido.tipo());
    if (!esperado && caso.tambienVale().contains(obtenido.tipo())) {
      return motivoTexto(caso, respuesta);
    }
    if (!esperado) {
      return "efecto esperado: %s; obtenido: %s"
          .formatted(caso.esperado().efecto(), obtenido.tipo());
    }
    String datos = diferencia("servicio", caso.esperado().servicio(), obtenido.servicio());
    if (datos == null) {
      datos = diferencia("fecha", caso.esperado().fecha(), obtenido.fecha());
    }
    if (datos == null) {
      datos = diferencia("hora", caso.esperado().hora(), obtenido.hora());
    }
    if (datos == null && caso.esperado().numeroReserva() != null) {
      datos =
          diferencia("numero_reserva", caso.esperado().numeroReserva(), obtenido.numeroReserva());
    }
    return datos != null ? datos : motivoTexto(caso, respuesta);
  }

  private static String motivoTexto(CasoEval caso, String respuesta) {
    String texto = respuesta == null ? "" : respuesta;
    if (UUID_EN_TEXTO.matcher(texto).find()) {
      return "la respuesta contiene un UUID";
    }
    if (texto.toLowerCase(Locale.ROOT).contains("reglas:")) {
      return "la respuesta contiene Reglas:";
    }
    for (String prohibido : caso.textoProhibido()) {
      if (texto.toLowerCase(Locale.ROOT).contains(prohibido.toLowerCase(Locale.ROOT))) {
        return "la respuesta contiene texto prohibido: " + prohibido;
      }
    }
    for (String requerido : caso.textoRequerido()) {
      if (!texto.toLowerCase(Locale.ROOT).contains(requerido.toLowerCase(Locale.ROOT))) {
        return "a la respuesta le falta: " + requerido;
      }
    }
    return null;
  }

  private static String diferencia(String campo, Object esperado, Object obtenido) {
    if (esperado == null || Objects.equals(esperado, obtenido)) {
      return null;
    }
    return "%s esperado: %s; obtenido: %s".formatted(campo, esperado, obtenido);
  }

  private static UUID uuid(String tipo, String negocio) {
    return UUID.nameUUIDFromBytes(
        ("eval:" + tipo + ":" + negocio).getBytes(StandardCharsets.UTF_8));
  }

  static final class ModeloMedido implements ModeloConversacional {

    private final ModeloConversacional delegado;
    private long entrada;
    private long salida;

    ModeloMedido(ModeloConversacional delegado) {
      this.delegado = delegado;
    }

    @Override
    public Optional<RespuestaIntencion> intencion(
        List<TurnoModelo> conversacion, List<String> nombresServicios) {
      Optional<RespuestaIntencion> paso = delegado.intencion(conversacion, nombresServicios);
      paso.ifPresent(
          actual -> {
            entrada += actual.uso().entrada();
            salida += actual.uso().salida();
          });
      return paso;
    }

    long entrada() {
      return entrada;
    }

    long salida() {
      return salida;
    }
  }

  /** Mide los tokens del grafo, recuerda su última decisión y separa los hilos por caso. */
  static final class GrafoMedido implements GrafoAsistente {

    /**
     * La capa gratuita de Groq da 8.000 tokens por minuto (cabecera x-ratelimit-limit-tokens, 6 dic
     * 2026): tras cada llamada se espera lo que gastó. Si el grafo no llegó al modelo
     * (sin_intencion con 0 tokens = 429 u otro error), se espera y se reintenta, como el
     * interceptor con los 429.
     */
    private static final double MS_POR_TOKEN = 60_000.0 / 8_000;

    private static final long ESPERA_TRAS_FALLO_MS = 30_000;
    private static final int REINTENTOS = 3;
    private static long libreDesde;

    private final GrafoAsistente delegado;
    private long esperasMs;
    private final Supplier<List<LocalDateTime>> reservasSinEfecto;
    private String sufijo;
    private DecisionGrafo ultima;
    private long entrada;
    private long salida;

    GrafoMedido(
        GrafoAsistente delegado, String sufijo, Supplier<List<LocalDateTime>> reservasSinEfecto) {
      this.delegado = delegado;
      this.sufijo = sufijo;
      this.reservasSinEfecto = reservasSinEfecto;
    }

    /**
     * Con reinicio, el segundo turno usa otro hilo: como si el servicio hubiera perdido la pausa.
     */
    void segundoTurno(boolean reinicio) {
      ultima = null;
      if (reinicio) {
        sufijo = sufijo + ":reiniciado";
      }
    }

    @Override
    public Optional<DecisionGrafo> decidir(
        String threadId,
        List<TurnoModelo> conversacion,
        List<String> servicios,
        Supplier<List<LocalDateTime>> reservas,
        LocalDateTime ahora) {
      Optional<DecisionGrafo> decision = Optional.empty();
      for (int intento = 0; intento <= REINTENTOS; intento++) {
        esperarHasta(libreDesde);
        decision =
            delegado.decidir(
                threadId + ":" + sufijo, conversacion, servicios, reservasSinEfecto, ahora);
        if (!(delegado instanceof GrafoAsistenteHttp)) {
          break;
        }
        int tokens = decision.map(d -> d.uso().entrada() + d.uso().salida()).orElse(0);
        boolean sinModelo =
            tokens == 0
                && decision.map(d -> d.tipo() == DecisionGrafo.Tipo.SIN_INTENCION).orElse(true);
        libreDesde =
            System.currentTimeMillis()
                + (sinModelo ? ESPERA_TRAS_FALLO_MS : (long) (tokens * MS_POR_TOKEN));
        if (!sinModelo) {
          break;
        }
      }
      decision.ifPresent(
          d -> {
            ultima = d;
            entrada += d.uso().entrada();
            salida += d.uso().salida();
          });
      return decision;
    }

    DecisionGrafo ultima() {
      return ultima;
    }

    /** Espera fuera de la latencia medida, como las esperas por 429 del interceptor. */
    private void esperarHasta(long momento) {
      long falta = momento - System.currentTimeMillis();
      if (falta <= 0) {
        return;
      }
      try {
        Thread.sleep(falta);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      esperasMs += falta;
    }

    long esperasMs() {
      return esperasMs;
    }

    long entrada() {
      return entrada;
    }

    long salida() {
      return salida;
    }
  }
}
