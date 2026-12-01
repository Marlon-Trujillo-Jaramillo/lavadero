package com.lavadero.invoicing.application.command;

import com.lavadero.shared.security.AlcanceSucursal;

/** Servicios completados en los últimos {@code dias} días sin factura. */
public record PorFacturarQuery(AlcanceSucursal alcance, int dias) {}
