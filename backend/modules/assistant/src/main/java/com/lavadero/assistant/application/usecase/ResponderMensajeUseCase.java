package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.FirmaTurnos;
import com.lavadero.assistant.application.port.LlamadaHerramienta;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.PasoModelo;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.scheduling.application.command.FichaClienteQuery;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Responde un mensaje del cliente. Primero intenta con el modelo de lenguaje (si hay cuota):
 * ejecuta las herramientas que pida, hasta {@value #MAX_PASOS} pasos. Si no hay modelo, se agotó la
 * cuota, falla o no termina, responde el {@link MotorReglas}: el cliente siempre recibe respuesta.
 *
 * <p>El historial lo manda el cliente: se descartan los turnos "asistente" sin firma válida (no
 * puede inventar un "ya confirmaste") y al modelo llegan solo los últimos {@value #TURNOS_MAX}, de
 * hasta {@value #TEXTO_TURNO_MAX} caracteres cada uno, para acotar el costo de cada llamada.
 *
 * <p>Sin {@code @Transactional} a propósito: una llamada al modelo tarda segundos y no debe tener
 * una transacción abierta. Cada herramienta abre la suya (los casos de uso que llama).
 */
@Service
public class ResponderMensajeUseCase
    implements UseCase<ResponderMensajeCommand, RespuestaAsistenteDto> {

  static final int MAX_PASOS = 5;
  static final int TURNOS_MAX = 10;
  static final int TEXTO_TURNO_MAX = 500;

  private final ModeloConversacional modelo;
  private final CuotaIa cuota;
  private final HerramientasLavadero herramientas;
  private final MotorReglas motorReglas;
  private final ObtenerFichaClienteUseCase obtenerFichaCliente;
  private final FirmaTurnos firma;
  private final Clock reloj;

  public ResponderMensajeUseCase(
      ModeloConversacional modelo,
      CuotaIa cuota,
      HerramientasLavadero herramientas,
      MotorReglas motorReglas,
      ObtenerFichaClienteUseCase obtenerFichaCliente,
      FirmaTurnos firma,
      Clock reloj) {
    this.modelo = modelo;
    this.cuota = cuota;
    this.herramientas = herramientas;
    this.motorReglas = motorReglas;
    this.obtenerFichaCliente = obtenerFichaCliente;
    this.firma = firma;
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
    if (cuota.consumir(TenantContext.requerido(), input.clienteId())) {
      Optional<String> conIa = conModelo(input, historial);
      if (conIa.isPresent()) {
        return respuesta(input, conIa.get(), RespuestaAsistenteDto.MOTOR_IA);
      }
    }
    return respuesta(
        input,
        motorReglas.responder(input.clienteId(), historial, input.mensaje()),
        RespuestaAsistenteDto.MOTOR_REGLAS);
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
    List<TurnoModelo> conversacion = new ArrayList<>();
    conversacion.add(new TurnoModelo.Sistema(instrucciones()));
    for (MensajeChat m : historial) {
      conversacion.add(
          m.esDelCliente()
              ? new TurnoModelo.Usuario(m.texto())
              : new TurnoModelo.Asistente(m.texto(), List.of()));
    }
    conversacion.add(new TurnoModelo.Usuario(input.mensaje()));

    for (int paso = 0; paso < MAX_PASOS; paso++) {
      Optional<PasoModelo> respuesta =
          modelo.siguientePaso(conversacion, herramientas.definiciones());
      if (respuesta.isEmpty()) {
        return Optional.empty();
      }
      PasoModelo actual = respuesta.get();
      if (!actual.pideHerramientas()) {
        String texto = actual.texto() == null ? "" : actual.texto().strip();
        return texto.isEmpty() ? Optional.empty() : Optional.of(texto);
      }
      conversacion.add(new TurnoModelo.Asistente(actual.texto(), actual.llamadas()));
      for (LlamadaHerramienta llamada : actual.llamadas()) {
        conversacion.add(
            new TurnoModelo.ResultadoHerramienta(
                llamada.id(), herramientas.ejecutar(input.clienteId(), llamada)));
      }
    }
    return Optional.empty();
  }

  private String instrucciones() {
    LocalDateTime ahora = LocalDateTime.now(reloj.withZone(FormatoAsistente.ZONA));
    return """
        Eres el asistente por WhatsApp de %s en Colombia.
        Hablas español de Colombia: cálido, breve (máximo 4 líneas) y sin tecnicismos.
        Hoy es %s y son las %s (hora de Colombia).
        Reglas:
        - Precios, horarios y reservas SIEMPRE con las herramientas. Nunca inventes precios,
          servicios ni horarios.
        - Antes de usar "reservar" o "cancelar_reserva", confirma con el cliente servicio, día y
          hora (o cuál reserva).
        - Nunca muestres ids internos al cliente.
        - Si piden algo que no puedes hacer (quejas, pagos, domicilios), di que un empleado le
          escribirá pronto.
        - No pidas datos personales.
        """
        .formatted(
            FormatoAsistente.negocio(herramientas.vertical()),
            FormatoAsistente.dia(ahora.toLocalDate()),
            FormatoAsistente.hora(ahora.atZone(FormatoAsistente.ZONA).toInstant()));
  }
}
