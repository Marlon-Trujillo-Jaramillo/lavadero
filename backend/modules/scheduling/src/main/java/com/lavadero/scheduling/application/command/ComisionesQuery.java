package com.lavadero.scheduling.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.time.Instant;
import java.util.UUID;

/**
 * Rango [desde, hasta). {@code sucursalId} opcional ({@code null} = todo el tenant); con alcance
 * restringido (ADMIN_SUCURSAL) se fuerza la propia.
 */
public record ComisionesQuery(
    Instant desde, Instant hasta, UUID sucursalId, AlcanceSucursal alcance) {}
