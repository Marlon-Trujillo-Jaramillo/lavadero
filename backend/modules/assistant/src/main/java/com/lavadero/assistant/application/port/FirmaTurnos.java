package com.lavadero.assistant.application.port;

import java.util.UUID;

/**
 * Firma las respuestas del asistente. El servidor no guarda conversaciones: el cliente devuelve el
 * historial y solo se creen los turnos "asistente" que traen una firma válida, así nadie puede
 * inventar un "ya confirmaste" para saltarse la confirmación antes de reservar.
 */
public interface FirmaTurnos {

  String firmar(UUID clienteId, String texto);

  boolean esValida(UUID clienteId, String texto, String firma);
}
