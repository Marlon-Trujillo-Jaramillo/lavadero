package com.lavadero.identity.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.math.BigDecimal;
import java.util.UUID;

public record CambiarComisionCommand(
    UUID empleadoId, BigDecimal porcentaje, AlcanceSucursal alcance) {}
