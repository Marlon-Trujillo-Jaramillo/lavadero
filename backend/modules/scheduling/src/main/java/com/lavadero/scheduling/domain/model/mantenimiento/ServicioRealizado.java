package com.lavadero.scheduling.domain.model.mantenimiento;

import java.time.LocalDate;
import java.util.Objects;

/**
 * La última vez que el vehículo recibió el servicio: la fecha y, si el empleado lo anotó, el
 * kilometraje de ese día.
 */
public record ServicioRealizado(LocalDate fecha, Integer kilometraje) {

  public ServicioRealizado {
    Objects.requireNonNull(fecha, "fecha no puede ser nula");
  }
}
