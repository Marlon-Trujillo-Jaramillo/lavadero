package com.lavadero.assistant.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

public record PreguntarNegocioCommand(UUID usuarioId, AlcanceSucursal alcance, String pregunta) {}
