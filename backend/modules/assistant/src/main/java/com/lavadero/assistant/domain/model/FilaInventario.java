package com.lavadero.assistant.domain.model;

import java.math.BigDecimal;

/** Existencia de un insumo y su mínimo, sin exponer datos de otras áreas. */
public record FilaInventario(
    String id,
    String insumo,
    BigDecimal cantidad,
    BigDecimal minimo,
    String unidad,
    boolean bajoMinimo) {}
