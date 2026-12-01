package com.lavadero.assistant.interfaces.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Mensaje del cliente con la conversación previa (el servidor no guarda conversaciones). */
public record MensajeAsistenteRequest(
    @Valid @Size(max = AsistenteLimites.HISTORIAL_MAX) List<MensajeChatRequest> historial,
    @NotBlank @Size(max = AsistenteLimites.MENSAJE_MAX) String mensaje) {}
