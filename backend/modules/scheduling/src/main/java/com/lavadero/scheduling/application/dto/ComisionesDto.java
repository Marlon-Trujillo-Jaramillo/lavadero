package com.lavadero.scheduling.application.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Comisiones de un rango: una fila por empleado (mayor comisión primero) y lo completado sin
 * empleado asignado, que no genera comisión.
 */
public record ComisionesDto(
    String moneda,
    List<Fila> empleados,
    int serviciosSinAsignar,
    BigDecimal ventasSinAsignar,
    BigDecimal totalComisiones) {

  public record Fila(
      UUID empleadoId, String nombre, int servicios, BigDecimal ventas, BigDecimal comision) {}
}
