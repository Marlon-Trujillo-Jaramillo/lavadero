package com.lavadero.invoicing.application.port;

import com.lavadero.invoicing.domain.model.TotalesFactura;
import java.time.Instant;

/**
 * Lo que el proveedor necesita para emitir una factura de venta a "consumidor final" por un
 * servicio. Sin datos personales del cliente: el lavadero factura a consumidor final salvo que el
 * cliente pida factura a su nombre (siguiente versión).
 */
public record SolicitudEmision(
    String nitEmisor,
    String razonSocialEmisor,
    String resolucion,
    String prefijo,
    long numero,
    Instant fecha,
    String descripcionServicio,
    TotalesFactura totales) {}
