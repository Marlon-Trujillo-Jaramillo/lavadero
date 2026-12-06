package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.AsignarEmpleadoCommand;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El dueño reasigna (o deja sin asignar) el empleado de una reserva activa. Mismas reglas que al
 * reservar: empleado activo de la sucursal y libre en ese horario, bajo el bloqueo de agenda.
 */
@Service
public class AsignarEmpleadoReservaUseCase implements UseCase<AsignarEmpleadoCommand, ReservaDto> {

  private final ReservaRepository reservaRepository;
  private final EmpleadoAgendaRepository empleadoAgendaRepository;

  public AsignarEmpleadoReservaUseCase(
      ReservaRepository reservaRepository, EmpleadoAgendaRepository empleadoAgendaRepository) {
    this.reservaRepository = reservaRepository;
    this.empleadoAgendaRepository = empleadoAgendaRepository;
  }

  @Override
  @Transactional
  public ReservaDto execute(AsignarEmpleadoCommand input) {
    Reserva reserva =
        ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance());
    if (!reserva.estaActiva()) {
      throw new ValidationException("Solo se reasigna una reserva pendiente o en curso");
    }
    if (input.empleadoId() != null) {
      EmpleadosDeReserva.exigirDeSucursal(
          empleadoAgendaRepository, input.empleadoId(), reserva.getSucursalId());
      reservaRepository.bloquearAgendaDeSucursal(reserva.getSucursalId());
      EmpleadosDeReserva.exigirLibre(
          input.empleadoId(),
          reservaRepository.findActivasPorSucursalYRango(
              reserva.getSucursalId(), reserva.getFechaHoraInicio(), reserva.getFechaHoraFin()),
          reserva.getFechaHoraInicio(),
          reserva.getFechaHoraFin(),
          reserva.getId());
    }
    reserva.asignarEmpleado(input.empleadoId());
    return EmpleadosDeReserva.conNombre(
        ReservaMapper.toDto(reservaRepository.save(reserva)), empleadoAgendaRepository);
  }
}
