package com.lavadero.invoicing.application.dto;

import java.math.BigDecimal;

public record DatosFiscalesDto(
    String nit,
    String razonSocial,
    String resolucion,
    String prefijo,
    long rangoDesde,
    long rangoHasta,
    long siguienteNumero,
    long numerosDisponibles,
    BigDecimal porcentajeIva) {}
