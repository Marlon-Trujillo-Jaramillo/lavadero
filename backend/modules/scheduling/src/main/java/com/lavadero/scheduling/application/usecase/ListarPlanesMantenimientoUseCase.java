package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.dto.PlanMantenimientoDto;
import com.lavadero.scheduling.domain.repository.PlanMantenimientoRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListarPlanesMantenimientoUseCase implements UseCase<Void, List<PlanMantenimientoDto>> {

  private final PlanMantenimientoRepository planRepository;

  public ListarPlanesMantenimientoUseCase(PlanMantenimientoRepository planRepository) {
    this.planRepository = planRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public List<PlanMantenimientoDto> execute(Void input) {
    return planRepository.listar().stream().map(PlanMantenimientoDto::from).toList();
  }
}
