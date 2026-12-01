package com.lavadero.assistant.interfaces.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Igual que {@link MensajeAsistenteRequest}, más el cliente a cuyo nombre se simula el chat. */
public record SimuladorAsistenteRequest(
    @NotNull UUID clienteId,
    @Valid @Size(max = AsistenteLimites.HISTORIAL_MAX) List<MensajeChatRequest> historial,
    @NotBlank @Size(max = AsistenteLimites.MENSAJE_MAX) String mensaje) {}
