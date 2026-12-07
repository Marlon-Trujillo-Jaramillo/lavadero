package com.lavadero.assistant.eval;

import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.FirmaTurnos;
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
import com.lavadero.assistant.infrastructure.ia.ModeloCompatibleOpenAi;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.security.TenantContext;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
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
        modo == ModoEval.REGLAS || modeloFijo != null
            ? null
            : new GrabacionInterceptor(modo, grabaciones);
    ModeloMedido modelo = new ModeloMedido(modeloFijo != null ? modeloFijo : modelo(interceptor));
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
            new ValidadorIntencion(NegocioFalso.RELOJ));
    UUID clienteId = uuid("cliente", caso.negocio());
    List<MensajeChat> historial = historial(caso, clienteId);
    TenantContext.set(uuid("tenant", caso.negocio()));
    long inicio = System.nanoTime();
    RespuestaAsistenteDto respuesta = null;
    RuntimeException excepcion = null;
    try {
      respuesta =
          useCase.execute(new ResponderMensajeCommand(clienteId, historial, caso.mensaje(), false));
    } catch (RuntimeException e) {
      excepcion = e;
    } finally {
      TenantContext.clear();
    }
    long transcurridaMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
    if (interceptor != null) {
      interceptor.verificar();
    }
    long esperasMs = interceptor == null ? 0 : interceptor.esperasMs();
    EfectoNegocio efecto = negocio.efecto();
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
        respuesta != null ? respuesta.motor() : modo == ModoEval.REGLAS ? "reglas" : "ia";
    return new ResultadoEval(
        caso.id(),
        caso.negocio(),
        caso.categoria(),
        motivo == null,
        motivo,
        efecto,
        motor,
        Math.max(0, transcurridaMs - esperasMs),
        modelo.entrada(),
        modelo.salida(),
        texto);
  }

  private ModeloConversacional modelo(GrabacionInterceptor interceptor) {
    if (modo == ModoEval.REGLAS) {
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
}
