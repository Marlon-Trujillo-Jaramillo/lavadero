package com.lavadero.invoicing.application.command;

import com.lavadero.shared.security.AlcanceSucursal;

public record ListarFacturasQuery(AlcanceSucursal alcance, int limite) {}
