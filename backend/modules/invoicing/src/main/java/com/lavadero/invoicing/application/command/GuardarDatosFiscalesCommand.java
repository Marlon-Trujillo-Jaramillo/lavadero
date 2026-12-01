package com.lavadero.invoicing.application.command;

import java.math.BigDecimal;

public record GuardarDatosFiscalesCommand(
    String nit,
    String razonSocial,
    String resolucion,
    String prefijo,
    long rangoDesde,
    long rangoHasta,
    BigDecimal porcentajeIva) {}
