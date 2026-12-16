package com.lavadero.scheduling.application.usecase;

import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.scheduling.application.command.ConfigurarPlanMantenimientoCommand;
import com.lavadero.scheduling.application.dto.PlanMantenimientoDto;
import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import com.lavadero.scheduling.domain.repository.PlanMantenimientoRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El dueño define cada cuánto se repite un servicio (spec 032). El servicio se resuelve por la capa
 * `application` de `catalog` (no por su tabla): si no existe en este tenant, falla con 404.
 */
@Service
public class ConfigurarPlanMantenimientoUseCase
    implements UseCase<ConfigurarPlanMantenimientoCommand, PlanMantenimientoDto> {

  private final PlanMantenimientoRepository planRepository;
  private final ObtenerServicioPorIdUseCase obtenerServicioPorIdUseCase;
  private final Clock reloj;

  public ConfigurarPlanMantenimientoUseCase(
      PlanMantenimientoRepository planRepository,
      ObtenerServicioPorIdUseCase obtenerServicioPorIdUseCase,
      Clock reloj) {
    this.planRepository = planRepository;
    this.obtenerServicioPorIdUseCase = obtenerServicioPorIdUseCase;
    this.reloj = reloj;
  }

  @Override
  @Transactional
  public PlanMantenimientoDto execute(ConfigurarPlanMantenimientoCommand input) {
    obtenerServicioPorIdUseCase.execute(input.servicioId());
    PlanMantenimiento plan =
        new PlanMantenimiento(
            TenantContext.requerido(),
            input.servicioId(),
            input.intervaloKm(),
            input.intervaloDias());
    return PlanMantenimientoDto.from(planRepository.guardar(plan, reloj.instant()));
  }
}
