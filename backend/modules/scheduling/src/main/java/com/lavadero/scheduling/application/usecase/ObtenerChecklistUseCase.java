package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ChecklistItemDto;
import com.lavadero.scheduling.domain.repository.ChecklistItemRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.tenant.application.usecase.ObtenerNegocioActualUseCase;
import com.lavadero.tenant.domain.model.Vertical;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ObtenerChecklistUseCase
    implements UseCase<ReservaStaffCommand, List<ChecklistItemDto>> {

  private final ReservaRepository reservaRepository;
  private final ChecklistItemRepository checklistItemRepository;
  private final ObtenerNegocioActualUseCase obtenerNegocioActualUseCase;

  public ObtenerChecklistUseCase(
      ReservaRepository reservaRepository,
      ChecklistItemRepository checklistItemRepository,
      ObtenerNegocioActualUseCase obtenerNegocioActualUseCase) {
    this.reservaRepository = reservaRepository;
    this.checklistItemRepository = checklistItemRepository;
    this.obtenerNegocioActualUseCase = obtenerNegocioActualUseCase;
  }

  @Override
  @Transactional(readOnly = true)
  public List<ChecklistItemDto> execute(ReservaStaffCommand input) {
    ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance());
    Vertical vertical = Vertical.valueOf(obtenerNegocioActualUseCase.execute(null).vertical());
    return ChecklistMapper.listaCompleta(input.reservaId(), checklistItemRepository, vertical);
  }
}
