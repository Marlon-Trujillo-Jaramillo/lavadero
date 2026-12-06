package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.scheduling.domain.service.DisponibilidadService;
import com.lavadero.shared.application.UseCase;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El empleado marca que el cliente llegó y el servicio inició. Si la reserva no tenía empleado y
 * quien la inicia es EMPLEADO y está libre a esa hora, queda asignada a él (spec 022).
 */
@Service
public class IniciarReservaUseCase implements UseCase<ReservaStaffCommand, ReservaDto> {

  private final ReservaRepository reservaRepository;

  public IniciarReservaUseCase(ReservaRepository reservaRepository) {
    this.reservaRepository = reservaRepository;
  }

  @Override
  @Transactional
  public ReservaDto execute(ReservaStaffCommand input) {
    Reserva reserva =
        ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance());
    if (reserva.getEmpleadoId().isEmpty()
        && input.empleadoQueActua() != null
        && libre(reserva, input.empleadoQueActua())) {
      reserva.iniciar(input.empleadoQueActua());
    } else {
      reserva.iniciar();
    }
    return ReservaMapper.toDto(reservaRepository.save(reserva));
  }

  /**
   * Bajo el candado de la agenda de la sucursal (igual que reasignar): un empleado que ya tiene
   * otra cita a esa hora inicia el servicio igual, pero la reserva queda sin asignar para que el
   * dueño la reasigne. Iniciar nunca falla por esto: la persona ya está atendiendo.
   */
  private boolean libre(Reserva reserva, UUID empleadoId) {
    reservaRepository.bloquearAgendaDeSucursal(reserva.getSucursalId());
    return DisponibilidadService.empleadoLibre(
        empleadoId,
        reservaRepository.findActivasPorSucursalYRango(
            reserva.getSucursalId(), reserva.getFechaHoraInicio(), reserva.getFechaHoraFin()),
        reserva.getFechaHoraInicio(),
        reserva.getFechaHoraFin(),
        reserva.getId());
  }
}
