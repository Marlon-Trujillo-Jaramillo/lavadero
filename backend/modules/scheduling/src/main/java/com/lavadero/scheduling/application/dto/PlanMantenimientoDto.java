package com.lavadero.scheduling.application.dto;

import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import java.util.UUID;

public record PlanMantenimientoDto(UUID servicioId, Integer intervaloKm, Integer intervaloDias) {

  public static PlanMantenimientoDto from(PlanMantenimiento plan) {
    return new PlanMantenimientoDto(plan.servicioId(), plan.intervaloKm(), plan.intervaloDias());
  }
}
