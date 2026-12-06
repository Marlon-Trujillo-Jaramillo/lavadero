package com.lavadero.scheduling.domain.model;

import com.lavadero.shared.domain.Money;
import java.util.Objects;
import java.util.UUID;

/**
 * Totales de reservas COMPLETADA de un empleado en un rango (spec 022). {@code empleadoId} nulo =
 * reservas sin empleado asignado (su comisión es cero).
 */
public record ComisionAgregada(UUID empleadoId, int servicios, Money ventas, Money comision) {

  public ComisionAgregada {
    Objects.requireNonNull(ventas, "ventas no puede ser nulo");
    Objects.requireNonNull(comision, "comision no puede ser nula");
  }
}
