package com.lavadero.scheduling.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Lo que la agenda necesita saber de un empleado (rol EMPLEADO, módulo identity-access): quién es,
 * en qué sucursal trabaja y su porcentaje de comisión vigente (spec 022).
 */
public record EmpleadoDeAgenda(
    UUID id, String nombre, UUID sucursalId, PorcentajeComision comision) {

  public EmpleadoDeAgenda {
    Objects.requireNonNull(id, "id no puede ser nulo");
    Objects.requireNonNull(nombre, "nombre no puede ser nulo");
    Objects.requireNonNull(comision, "comision no puede ser nula");
  }

  public boolean trabajaEn(UUID sucursal) {
    return sucursal != null && sucursal.equals(sucursalId);
  }
}
