package com.lavadero.invoicing.interfaces.rest.dto;

import com.lavadero.invoicing.application.dto.DatosFiscalesDto;

/**
 * {@code datos} null = el lavadero aún no configura la facturación. {@code proveedor} = "simulado"
 * (demo, no envía nada a la DIAN) o el proveedor real.
 */
public record EstadoFacturacionResponse(DatosFiscalesDto datos, String proveedor) {}
