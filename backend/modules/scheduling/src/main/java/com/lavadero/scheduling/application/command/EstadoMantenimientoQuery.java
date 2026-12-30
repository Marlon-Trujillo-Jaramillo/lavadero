package com.lavadero.scheduling.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

public record EstadoMantenimientoQuery(UUID sucursalId, AlcanceSucursal alcance) {}
