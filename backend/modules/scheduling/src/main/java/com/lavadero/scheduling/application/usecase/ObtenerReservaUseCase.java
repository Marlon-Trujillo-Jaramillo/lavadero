package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Una reserva para el staff, dentro de su alcance (un ADMIN_SUCURSAL solo ve las de su sucursal;
 * 403 para las demás, igual que {@link IniciarReservaUseCase}). La usa la facturación electrónica.
 */
@Service
public class ObtenerReservaUseCase implements UseCase<ReservaStaffCommand, ReservaDto> {

  private final ReservaRepository reservaRepository;

  public ObtenerReservaUseCase(ReservaRepository reservaRepository) {
    this.reservaRepository = reservaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public ReservaDto execute(ReservaStaffCommand input) {
    return ReservaMapper.toDto(
        ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance()));
  }
}
