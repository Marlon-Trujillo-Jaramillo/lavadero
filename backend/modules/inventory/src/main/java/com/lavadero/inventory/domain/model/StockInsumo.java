package com.lavadero.inventory.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Existencias de un insumo en una sucursal. {@code cantidad} puede ser negativa si se gastó más de
 * lo registrado: es una señal para contar la bodega, no un error.
 */
public record StockInsumo(UUID insumoId, UUID sucursalId, BigDecimal cantidad, BigDecimal minimo) {

  /**
   * Hay que reponer si está en o bajo su mínimo (cuando hay un mínimo definido, mayor que cero) o si
   * la existencia es negativa: aunque no tenga mínimo, un negativo significa que se gastó más de lo
   * registrado y hay que contar la bodega.
   */
  public boolean bajoMinimo() {
    if (cantidad.signum() < 0) {
      return true;
    }
    return minimo.signum() > 0 && cantidad.compareTo(minimo) <= 0;
  }

  public static StockInsumo vacio(UUID insumoId, UUID sucursalId) {
    return new StockInsumo(insumoId, sucursalId, BigDecimal.ZERO, BigDecimal.ZERO);
  }
}
