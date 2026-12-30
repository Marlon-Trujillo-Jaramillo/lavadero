package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.DecisionGrafo;
import com.lavadero.assistant.application.port.FirmaTurnos;
import com.lavadero.assistant.application.port.GrafoAsistente;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.command.FichaClienteQuery;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ApplicationException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Responde un mensaje del cliente. Con cuota y catálogo prueba primero el grafo; si no está
 * disponible, le pide al modelo de lenguaje solo la {@link Intencion} en JSON. El backend siempre
 * la valida y, si es válida, actúa y redacta con el {@link EjecutorIntencion}. El camino directo
 * del modelo hace UN reintento con los errores; cualquier fallo termina en las reglas: el cliente
 * siempre recibe respuesta.
 *
 * <p>El historial lo manda el cliente: se descartan los turnos "asistente" sin firma válida (no
 * puede inventar un "ya confirmaste") y al modelo llegan solo los últimos {@value #TURNOS_MAX}, de
 * hasta {@value #TEXTO_TURNO_MAX} caracteres cada uno, para acotar el costo de cada llamada.
 *
 * <p>Sin {@code @Transactional} a propósito: una llamada al modelo tarda segundos y no debe tener
 * una transacción abierta. Cada operación del negocio abre la suya (los casos de uso que llama).
 */
@Service
public class ResponderMensajeUseCase
    implements UseCase<ResponderMensajeCommand, RespuestaAsistenteDto> {

  private static final Logger LOG = LoggerFactory.getLogger(ResponderMensajeUseCase.class);

  static final int TURNOS_MAX = 10;
  static final int TEXTO_TURNO_MAX = 500;

  private final ModeloConversacional modelo;
  private final CuotaIa cuota;
  private final HerramientasLavadero herramientas;
  private final InterpreteReglas interprete;
  private final EjecutorIntencion ejecutor;
  private final InstruccionesModelo instrucciones;
  private final ObtenerFichaClienteUseCase obtenerFichaCliente;
  private final FirmaTurnos firma;
  private final ValidadorIntencion validador;
  private final GrafoAsistente grafo;
  private final ResponderPregunta preguntas;
  private final Aconsejar aconsejar;
  private final Clock reloj;

  public ResponderMensajeUseCase(
      ModeloConversacional modelo,
      CuotaIa cuota,
      HerramientasLavadero herramientas,
      InterpreteReglas interprete,
      EjecutorIntencion ejecutor,
      InstruccionesModelo instrucciones,
      ObtenerFichaClienteUseCase obtenerFichaCliente,
      FirmaTurnos firma,
      ValidadorIntencion validador,
      GrafoAsistente grafo,
      ResponderPregunta preguntas,
      Aconsejar aconsejar,
      Clock reloj) {
    this.modelo = modelo;
    this.cuota = cuota;
    this.herramientas = herramientas;
    this.interprete = interprete;
    this.ejecutor = ejecutor;
    this.instrucciones = instrucciones;
    this.obtenerFichaCliente = obtenerFichaCliente;
    this.firma = firma;
    this.validador = validador;
    this.grafo = grafo;
    this.preguntas = preguntas;
    this.aconsejar = aconsejar;
    this.reloj = reloj;
  }

  @Override
  public RespuestaAsistenteDto execute(ResponderMensajeCommand input) {
    if (input.simulado()) {
      // 404 si el id no es un cliente de este lavadero (p. ej. un empleado): el simulador no
      // puede reservar a nombre de cualquier usuario.
      obtenerFichaCliente.execute(
          new FichaClienteQuery(input.clienteId(), null, AlcanceSucursal.todoElTenant()));
    }
    List<MensajeChat> historial = historialConfiable(input);
    // Un "hola" o un "gracias" solos no gastan cuota ni pasan por el modelo (spec 032).
    Optional<Intencion> cortesia = interprete.cortesia(input.mensaje(), historial);
    if (cortesia.isPresent()) {
      return respuesta(
          input,
          ejecutor.actuar(input.clienteId(), cortesia.get()),
          RespuestaAsistenteDto.MOTOR_REGLAS);
    }
    if (cuota.consumir(TenantContext.requerido(), input.clienteId())) {
      List<String> nombres = herramientas.servicios().stream().map(ServicioDto::nombre).toList();
      if (!nombres.isEmpty()) {
        Optional<DecisionGrafo> decision = conGrafo(input, historial, nombres);
        if (decision.isPresent()) {
          return respuestaConGrafo(input, historial, nombres, decision.get());
        }
        Optional<String> conIa = conModelo(input, historial, nombres);
        if (conIa.isPresent()) {
          return respuesta(input, conIa.get(), RespuestaAsistenteDto.MOTOR_IA);
        }
      }
    }
    return respuesta(input, conReglas(input, historial), RespuestaAsistenteDto.MOTOR_REGLAS);
  }

  private RespuestaAsistenteDto respuestaConGrafo(
      ResponderMensajeCommand input,
      List<MensajeChat> historial,
      List<String> nombres,
      DecisionGrafo decision) {
    return switch (decision.tipo()) {
      case INTENCION -> respuestaConIntencionDelGrafo(input, historial, nombres, decision);
      case CONFIRMAR_CANCELACION ->
          respuesta(
              input,
              ejecutor.pedirConfirmacionCancelar(input.clienteId(), decision.inicio()),
              RespuestaAsistenteDto.MOTOR_GRAFO);
      case CANCELACION_CONFIRMADA ->
          respuesta(
              input,
              ejecutor.cancelarPorInicio(
                  input.clienteId(), decision.inicio(), ultimoDelAsistente(historial)),
              RespuestaAsistenteDto.MOTOR_GRAFO);
      case CANCELACION_DESCARTADA ->
          respuesta(
              input,
              "Listo, no cancelé nada. Tu reserva sigue en pie.",
              RespuestaAsistenteDto.MOTOR_GRAFO);
      case SIN_INTENCION ->
          respuesta(input, conReglas(input, historial), RespuestaAsistenteDto.MOTOR_REGLAS);
    };
  }

  private RespuestaAsistenteDto respuestaConIntencionDelGrafo(
      ResponderMensajeCommand input,
      List<MensajeChat> historial,
      List<String> nombres,
      DecisionGrafo decision) {
    List<String> errores =
        validador.validar(
            decision.intencion(),
            nombres,
            () -> herramientas.proximasReservas(input.clienteId()).size());
    return errores.isEmpty()
        ? respuesta(
            input,
            actuar(input, historial, decision.intencion(), true),
            RespuestaAsistenteDto.MOTOR_GRAFO)
        : respuesta(input, conReglas(input, historial), RespuestaAsistenteDto.MOTOR_REGLAS);
  }

  private Optional<DecisionGrafo> conGrafo(
      ResponderMensajeCommand input, List<MensajeChat> historial, List<String> nombres) {
    String threadId = firma.firmar(input.clienteId(), "grafo-hilo:" + TenantContext.requerido());
    return grafo.decidir(
        threadId,
        conversacion(input, historial, nombres),
        nombres,
        () -> reservasParaGrafo(input.clienteId()),
        LocalDateTime.now(reloj.withZone(FormatoAsistente.ZONA)));
  }

  /** El último turno firmado del asistente (el historial ya viene filtrado por firma). */
  private static String ultimoDelAsistente(List<MensajeChat> historial) {
    for (int i = historial.size() - 1; i >= 0; i--) {
      if (!historial.get(i).esDelCliente()) {
        return historial.get(i).texto();
      }
    }
    return null;
  }

  private List<LocalDateTime> reservasParaGrafo(UUID clienteId) {
    return herramientas.proximasReservas(clienteId).stream()
        .map(r -> r.fechaHoraInicio().atZone(FormatoAsistente.ZONA).toLocalDateTime())
        .toList();
  }

  private String conReglas(ResponderMensajeCommand input, List<MensajeChat> historial) {
    try {
      return actuar(input, historial, interprete.interpretar(input.mensaje(), historial), false);
    } catch (ApplicationException e) {
      return EjecutorIntencion.sinCompletar(e);
    }
  }

  /**
   * Una pregunta se responde con la base de conocimiento; un consejo, con el aconsejador (spec 033,
   * redacta con el catálogo); lo demás, con el ejecutor. Redactar con el modelo es otra llamada a
   * Groq, así que consume cuota; sin cuota se responde con el fragmento tal cual. Si la base falla,
   * la pregunta recibe la respuesta de "otra": el chat nunca da 500.
   */
  private String actuar(
      ResponderMensajeCommand input,
      List<MensajeChat> historial,
      Intencion intencion,
      boolean conIa) {
    if (intencion.accion() == Intencion.Accion.CONSEJO) {
      return aconsejar.aconsejar(
          input.mensaje(),
          historial,
          conIa && cuota.consumir(TenantContext.requerido(), input.clienteId()));
    }
    if (intencion.accion() != Intencion.Accion.PREGUNTA) {
      return ejecutor.actuar(input.clienteId(), intencion);
    }
    try {
      return preguntas.responder(
          input.mensaje(), conIa && cuota.consumir(TenantContext.requerido(), input.clienteId()));
    } catch (RuntimeException e) {
      LOG.warn("Asistente: la base de conocimiento falló ({})", e.getClass().getSimpleName());
      return ejecutor.actuar(input.clienteId(), Intencion.de(Intencion.Accion.OTRA));
    }
  }

  private RespuestaAsistenteDto respuesta(
      ResponderMensajeCommand input, String texto, String motor) {
    return new RespuestaAsistenteDto(texto, motor, firma.firmar(input.clienteId(), texto));
  }

  private List<MensajeChat> historialConfiable(ResponderMensajeCommand input) {
    List<MensajeChat> confiables =
        input.historial().stream()
            .filter(
                m -> m.esDelCliente() || firma.esValida(input.clienteId(), m.texto(), m.firma()))
            .toList();
    return confiables
        .subList(Math.max(0, confiables.size() - TURNOS_MAX), confiables.size())
        .stream()
        .map(
            m ->
                m.texto().length() <= TEXTO_TURNO_MAX
                    ? m
                    : new MensajeChat(m.autor(), m.texto().substring(0, TEXTO_TURNO_MAX)))
        .toList();
  }

  private List<TurnoModelo> conversacion(
      ResponderMensajeCommand input, List<MensajeChat> historial, List<String> nombres) {
    List<TurnoModelo> conversacion = new ArrayList<>();
    conversacion.add(new TurnoModelo.Sistema(instrucciones.texto(nombres)));
    for (MensajeChat m : historial) {
      conversacion.add(
          m.esDelCliente()
              ? new TurnoModelo.Usuario(m.texto())
              : new TurnoModelo.Asistente(m.texto()));
    }
    conversacion.add(new TurnoModelo.Usuario(input.mensaje()));
    return conversacion;
  }

  private Optional<String> conModelo(
      ResponderMensajeCommand input, List<MensajeChat> historial, List<String> nombres) {
    if (nombres.isEmpty()) {
      return Optional.empty();
    }
    List<TurnoModelo> conversacion = conversacion(input, historial, nombres);

    Optional<RespuestaIntencion> primera = modelo.intencion(conversacion, nombres);
    if (primera.isEmpty()) {
      return Optional.empty();
    }
    List<String> errores = errores(primera.get(), nombres, input.clienteId());
    if (errores.isEmpty()) {
      return Optional.of(actuar(input, historial, primera.get().intencion(), true));
    }
    conversacion.add(new TurnoModelo.Asistente(primera.get().texto()));
    conversacion.add(
        new TurnoModelo.Usuario(
            "Tu respuesta tiene estos errores:\n- "
                + String.join("\n- ", errores)
                + "\nResponde de nuevo solo el JSON, corregido."));
    Optional<RespuestaIntencion> segunda = modelo.intencion(conversacion, nombres);
    if (segunda.isPresent() && errores(segunda.get(), nombres, input.clienteId()).isEmpty()) {
      return Optional.of(actuar(input, historial, segunda.get().intencion(), true));
    }
    return Optional.empty();
  }

  /** Por qué la respuesta del modelo no sirve (lista vacía = sirve). */
  private List<String> errores(RespuestaIntencion respuesta, List<String> nombres, UUID clienteId) {
    if (respuesta.intencion() == null) {
      return List.of(
          respuesta.problema() == null ? "No se pudo leer el JSON." : respuesta.problema());
    }
    return validador.validar(
        respuesta.intencion(), nombres, () -> herramientas.proximasReservas(clienteId).size());
  }
}
