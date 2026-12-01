package com.lavadero.assistant.application.command;

import com.lavadero.assistant.domain.model.MensajeChat;
import java.util.List;
import java.util.UUID;

/**
 * {@code clienteId}: a nombre de quién actúa el asistente (del JWT del cliente, o el cliente que
 * eligió el dueño en el simulador). {@code historial}: la conversación previa, la envía el cliente.
 * {@code simulado}: el id viene del cuerpo (simulador), así que se verifica que sea un cliente.
 */
public record ResponderMensajeCommand(
    UUID clienteId, List<MensajeChat> historial, String mensaje, boolean simulado) {

  public ResponderMensajeCommand {
    historial = historial == null ? List.of() : List.copyOf(historial);
  }
}
