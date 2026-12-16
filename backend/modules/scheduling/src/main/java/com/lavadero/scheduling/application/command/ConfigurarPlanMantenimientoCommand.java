package com.lavadero.scheduling.application.command;

import java.util.UUID;

public record ConfigurarPlanMantenimientoCommand(
    UUID servicioId, Integer intervaloKm, Integer intervaloDias) {}
