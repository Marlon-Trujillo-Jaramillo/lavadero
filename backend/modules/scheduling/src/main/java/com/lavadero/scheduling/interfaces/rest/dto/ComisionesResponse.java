package com.lavadero.scheduling.interfaces.rest.dto;

import com.lavadero.scheduling.application.dto.ComisionesDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ComisionesResponse(
    String moneda,
    List<Fila> empleados,
    int serviciosSinAsignar,
    BigDecimal ventasSinAsignar,
    BigDecimal totalComisiones) {

  public record Fila(
      UUID empleadoId, String nombre, int servicios, BigDecimal ventas, BigDecimal comision) {}

  public static ComisionesResponse from(ComisionesDto dto) {
    return new ComisionesResponse(
        dto.moneda(),
        dto.empleados().stream()
            .map(f -> new Fila(f.empleadoId(), f.nombre(), f.servicios(), f.ventas(), f.comision()))
            .toList(),
        dto.serviciosSinAsignar(),
        dto.ventasSinAsignar(),
        dto.totalComisiones());
  }
}
