package com.lavadero.invoicing.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/** {@code alcance} del JWT: un ADMIN_SUCURSAL solo factura servicios de su sucursal. */
public record FacturarReservaCommand(UUID reservaId, AlcanceSucursal alcance) {}
