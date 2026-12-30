package com.lavadero.scheduling.domain.model.mantenimiento;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Lo que marcaba el odómetro del vehículo en un momento (se anota al completar una reserva). */
public record LecturaKilometraje(
    UUID id,
    UUID tenantId,
    UUID vehiculoId,
    UUID reservaId,
    int kilometraje,
    Instant registradaEn) {

  static final int KM_MAX = 3_000_000;

  public LecturaKilometraje {
    Objects.requireNonNull(id, "id no puede ser nulo");
    Objects.requireNonNull(tenantId, "tenantId no puede ser nulo");
    Objects.requireNonNull(vehiculoId, "vehiculoId no puede ser nulo");
    Objects.requireNonNull(registradaEn, "registradaEn no puede ser nulo");
    if (kilometraje < 0 || kilometraje > KM_MAX) {
      throw new IllegalArgumentException(
          "El kilometraje debe estar entre 0 y %d".formatted(KM_MAX));
    }
  }

  /**
   * Nueva lectura. Un odómetro no retrocede: si hay una lectura anterior mayor, es un error de
   * digitación y se rechaza (así el ritmo de km por día no se vuelve negativo).
   */
  public static LecturaKilometraje nueva(
      UUID tenantId,
      UUID vehiculoId,
      UUID reservaId,
      int kilometraje,
      Instant ahora,
      Integer ultimoKilometraje) {
    if (ultimoKilometraje != null && kilometraje < ultimoKilometraje) {
      throw new IllegalArgumentException(
          "El kilometraje (%d) no puede ser menor que la última lectura del vehículo (%d)"
              .formatted(kilometraje, ultimoKilometraje));
    }
    return new LecturaKilometraje(
        UUID.randomUUID(), tenantId, vehiculoId, reservaId, kilometraje, ahora);
  }

  /**
   * La misma lectura con el kilometraje corregido (error de digitación). Debe seguir cabiendo entre
   * la anterior y la siguiente del vehículo.
   */
  public LecturaKilometraje corregida(int nuevoKm, List<LecturaKilometraje> delVehiculo) {
    for (LecturaKilometraje otra : delVehiculo) {
      boolean menorQueAnterior =
          otra.registradaEn.isBefore(registradaEn) && nuevoKm < otra.kilometraje;
      boolean mayorQueSiguiente =
          otra.registradaEn.isAfter(registradaEn) && nuevoKm > otra.kilometraje;
      if (menorQueAnterior || mayorQueSiguiente) {
        throw new IllegalArgumentException(
            "El kilometraje (%d) no cuadra con otra lectura del vehículo (%d)"
                .formatted(nuevoKm, otra.kilometraje));
      }
    }
    return new LecturaKilometraje(id, tenantId, vehiculoId, reservaId, nuevoKm, registradaEn);
  }
}
