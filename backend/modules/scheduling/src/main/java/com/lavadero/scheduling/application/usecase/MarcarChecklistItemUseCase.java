package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.MarcarChecklistItemCommand;
import com.lavadero.scheduling.application.dto.ChecklistItemDto;
import com.lavadero.scheduling.domain.model.ChecklistItem;
import com.lavadero.scheduling.domain.repository.ChecklistItemRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.usecase.ObtenerNegocioActualUseCase;
import com.lavadero.tenant.domain.model.Vertical;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarcarChecklistItemUseCase
    implements UseCase<MarcarChecklistItemCommand, List<ChecklistItemDto>> {

  private final ReservaRepository reservaRepository;
  private final ChecklistItemRepository checklistItemRepository;
  private final ObtenerNegocioActualUseCase obtenerNegocioActualUseCase;

  public MarcarChecklistItemUseCase(
      ReservaRepository reservaRepository,
      ChecklistItemRepository checklistItemRepository,
      ObtenerNegocioActualUseCase obtenerNegocioActualUseCase) {
    this.reservaRepository = reservaRepository;
    this.checklistItemRepository = checklistItemRepository;
    this.obtenerNegocioActualUseCase = obtenerNegocioActualUseCase;
  }

  @Override
  @Transactional
  public List<ChecklistItemDto> execute(MarcarChecklistItemCommand input) {
    ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance());
    Vertical vertical = Vertical.valueOf(obtenerNegocioActualUseCase.execute(null).vertical());
    if (input.tipo().getVertical() != vertical) {
      throw new ValidationException("El tipo de checklist no pertenece a la vertical del negocio");
    }

    ChecklistItem item =
        checklistItemRepository
            .findByReservaIdAndTipo(input.reservaId(), input.tipo())
            .orElseGet(
                () ->
                    ChecklistItem.nuevo(
                        TenantContext.requerido(), input.reservaId(), input.tipo()));
    item.marcar(input.completado());
    checklistItemRepository.save(item);

    return ChecklistMapper.listaCompleta(input.reservaId(), checklistItemRepository, vertical);
  }
}
