package com.lavadero.scheduling.application.command;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Horarios en que cabe {@code servicioId} en {@code sucursalId} el día {@code fecha} (Colombia).
 */
public record HorariosLibresQuery(
    UUID sucursalId, UUID servicioId, LocalDate fecha, UUID empleadoId) {

  /** Sin empleado: solo la capacidad de la sucursal. */
  public HorariosLibresQuery(UUID sucursalId, UUID servicioId, LocalDate fecha) {
    this(sucursalId, servicioId, fecha, null);
  }
}
