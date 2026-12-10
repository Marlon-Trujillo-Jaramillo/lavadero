package com.lavadero.assistant.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/** Una pregunta del dueño o del admin de sucursal sobre sus números (spec 030). */
public record PreguntarDatosCommand(UUID usuarioId, AlcanceSucursal alcance, String pregunta) {}
