package com.lavadero.invoicing.application.port;

import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import java.time.Instant;

/**
 * Lo que el proveedor necesita para emitir una factura de venta por un servicio. {@code adquirente}
 * null = "consumidor final"; con datos, la factura va a nombre del cliente.
 */
public record SolicitudEmision(
    String nitEmisor,
    String razonSocialEmisor,
    String resolucion,
    String prefijo,
    long numero,
    Instant fecha,
    String descripcionServicio,
    TotalesFactura totales,
    Adquirente adquirente) {}
