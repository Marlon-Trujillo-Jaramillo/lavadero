package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import java.time.Instant;
import java.util.List;

public interface PlanMantenimientoRepository {

  /** Crea o reemplaza el plan del servicio (uno por servicio y tenant). */
  PlanMantenimiento guardar(PlanMantenimiento plan, Instant actualizadoEn);

  List<PlanMantenimiento> listar();
}
