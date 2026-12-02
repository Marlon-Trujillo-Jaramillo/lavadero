package com.lavadero.assistant.interfaces.rest.dto;

import com.lavadero.assistant.domain.model.MensajeChat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Un mensaje previo de la conversación: {@code autor} es "cliente" o "asistente". Los del asistente
 * se devuelven con la {@code firma} que vino en su respuesta; sin ella se descartan.
 */
public record MensajeChatRequest(
    @NotNull @Pattern(regexp = "cliente|asistente") String autor,
    @NotNull @Size(max = AsistenteLimites.TEXTO_HISTORIAL_MAX) String texto,
    @Size(max = AsistenteLimites.FIRMA_MAX) String firma) {

  public MensajeChat toDomain() {
    return new MensajeChat(
        "cliente".equals(autor) ? MensajeChat.Autor.CLIENTE : MensajeChat.Autor.ASISTENTE,
        texto,
        firma);
  }
}
