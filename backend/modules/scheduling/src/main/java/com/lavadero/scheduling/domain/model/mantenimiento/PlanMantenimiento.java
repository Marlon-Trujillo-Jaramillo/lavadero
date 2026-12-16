package com.lavadero.scheduling.domain.model.mantenimiento;

import java.util.Objects;
import java.util.UUID;

/**
 * Cada cuánto se repite un servicio del catálogo para un mismo vehículo: cada {@code intervaloKm}
 * kilómetros, cada {@code intervaloDias} días, o ambos (vence lo que llegue primero). Ver
 * docs/specs/032-mantenimiento-preventivo.md.
 */
public record PlanMantenimiento(
    UUID tenantId, UUID servicioId, Integer intervaloKm, Integer intervaloDias) {

  static final int KM_MIN = 100;
  static final int KM_MAX = 200_000;
  static final int DIAS_MAX = 3650;

  public PlanMantenimiento {
    Objects.requireNonNull(tenantId, "tenantId no puede ser nulo");
    Objects.requireNonNull(servicioId, "servicioId no puede ser nulo");
    if (intervaloKm == null && intervaloDias == null) {
      throw new IllegalArgumentException("El plan necesita un intervalo en km, en días o ambos");
    }
    if (intervaloKm != null && (intervaloKm < KM_MIN || intervaloKm > KM_MAX)) {
      throw new IllegalArgumentException(
          "El intervalo en km debe estar entre %d y %d".formatted(KM_MIN, KM_MAX));
    }
    if (intervaloDias != null && (intervaloDias < 1 || intervaloDias > DIAS_MAX)) {
      throw new IllegalArgumentException(
          "El intervalo en días debe estar entre 1 y %d".formatted(DIAS_MAX));
    }
  }
}
