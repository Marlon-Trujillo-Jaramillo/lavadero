package com.lavadero.invoicing.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FacturaDto(
    UUID id,
    UUID reservaId,
    UUID sucursalId,
    String numero,
    String estado,
    String cufe,
    String pdfUrl,
    String motivo,
    BigDecimal subtotal,
    BigDecimal iva,
    BigDecimal total,
    String moneda,
    String cliente,
    Instant creadaEn) {}
