package com.lavadero.scheduling.interfaces.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CompletarConKilometrajeRequest(
    @NotNull @Min(0) @Max(3_000_000) Integer kilometraje) {}
