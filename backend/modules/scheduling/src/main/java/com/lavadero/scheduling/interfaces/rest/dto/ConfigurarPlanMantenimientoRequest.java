package com.lavadero.scheduling.interfaces.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Al menos uno de los dos intervalos; el dominio lo exige y responde 400 si faltan ambos. */
public record ConfigurarPlanMantenimientoRequest(
    @Min(100) @Max(200_000) Integer intervaloKm, @Min(1) @Max(3650) Integer intervaloDias) {}
