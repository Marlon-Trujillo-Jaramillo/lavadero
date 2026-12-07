package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.FirmaTurnos;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Responde un mensaje del cliente. Primero le pide al modelo de lenguaje (si hay cuota) solo la
 * {@link Intencion} en JSON; el backend la valida y, si es válida, actúa y redacta con el {@link
 * EjecutorIntencion}. Si el JSON no se lee o no pasa la validación, hace UN reintento mandándole
 * los errores; si vuelve a fallar (o no hay modelo, se agotó la cuota o falla), responden las
 * reglas: el cliente siempre recibe respuesta.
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

  public ResponderMensajeUseCase(
      ModeloConversacional modelo,
      CuotaIa cuota,
      HerramientasLavadero herramientas,
      InterpreteReglas interprete,
      EjecutorIntencion ejecutor,
      InstruccionesModelo instrucciones,
      ObtenerFichaClienteUseCase obtenerFichaCliente,
      FirmaTurnos firma,
      ValidadorIntencion validador) {
    this.modelo = modelo;
    this.cuota = cuota;
    this.herramientas = herramientas;
    this.interprete = interprete;
    this.ejecutor = ejecutor;
    this.instrucciones = instrucciones;
    this.obtenerFichaCliente = obtenerFichaCliente;
    this.firma = firma;
    this.validador = validador;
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
    if (cuota.consumir(TenantContext.requerido(), input.clienteId())) {
      Optional<String> conIa = conModelo(input, historial);
      if (conIa.isPresent()) {
        return respuesta(input, conIa.get(), RespuestaAsistenteDto.MOTOR_IA);
      }
    }
    return respuesta(input, conReglas(input, historial), RespuestaAsistenteDto.MOTOR_REGLAS);
  }

  private String conReglas(ResponderMensajeCommand input, List<MensajeChat> historial) {
    try {
      return ejecutor.actuar(input.clienteId(), interprete.interpretar(input.mensaje(), historial));
    } catch (ApplicationException e) {
      return EjecutorIntencion.sinCompletar(e);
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

  private Optional<String> conModelo(ResponderMensajeCommand input, List<MensajeChat> historial) {
    List<String> nombres = herramientas.servicios().stream().map(ServicioDto::nombre).toList();
    if (nombres.isEmpty()) {
      return Optional.empty();
    }
    List<TurnoModelo> conversacion = new ArrayList<>();
    conversacion.add(new TurnoModelo.Sistema(instrucciones.texto(nombres)));
    for (MensajeChat m : historial) {
      conversacion.add(
          m.esDelCliente()
              ? new TurnoModelo.Usuario(m.texto())
              : new TurnoModelo.Asistente(m.texto()));
    }
    conversacion.add(new TurnoModelo.Usuario(input.mensaje()));

    Optional<RespuestaIntencion> primera = modelo.intencion(conversacion, nombres);
    if (primera.isEmpty()) {
      return Optional.empty();
    }
    List<String> errores = errores(primera.get(), nombres, input.clienteId());
    if (errores.isEmpty()) {
      return Optional.of(ejecutor.actuar(input.clienteId(), primera.get().intencion()));
    }
    conversacion.add(new TurnoModelo.Asistente(primera.get().texto()));
    conversacion.add(
        new TurnoModelo.Usuario(
            "Tu respuesta tiene estos errores:\n- "
                + String.join("\n- ", errores)
                + "\nResponde de nuevo solo el JSON, corregido."));
    Optional<RespuestaIntencion> segunda = modelo.intencion(conversacion, nombres);
    if (segunda.isPresent() && errores(segunda.get(), nombres, input.clienteId()).isEmpty()) {
      return Optional.of(ejecutor.actuar(input.clienteId(), segunda.get().intencion()));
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
