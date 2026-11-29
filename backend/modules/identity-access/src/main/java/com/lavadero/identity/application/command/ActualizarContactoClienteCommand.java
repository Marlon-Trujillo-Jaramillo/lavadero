package com.lavadero.identity.application.command;

import java.util.UUID;

/** Celular (texto tal cual lo escribió el cliente, puede ser {@code null}) y consentimiento. */
public record ActualizarContactoClienteCommand(
    UUID usuarioId, String telefono, boolean aceptaWhatsapp) {}
