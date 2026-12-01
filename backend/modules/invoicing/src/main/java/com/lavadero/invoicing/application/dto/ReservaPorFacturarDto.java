package com.lavadero.invoicing.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Un servicio completado que aún no tiene factura. */
public record ReservaPorFacturarDto(
    UUID reservaId,
    UUID sucursalId,
    String servicio,
    String cliente,
    Instant fecha,
    BigDecimal precio,
    String moneda) {}
