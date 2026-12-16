package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.CompletarReservaConKilometrajeCommand;
import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import com.lavadero.scheduling.domain.repository.LecturaKilometrajeRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Completa la reserva (reusa {@link CompletarReservaUseCase} tal cual) y anota el kilometraje del
 * vehículo, todo en una sola transacción: si la lectura es inválida (p. ej. menor que la anterior),
 * la reserva tampoco queda completada. Ver docs/specs/032-mantenimiento-preventivo.md.
 */
@Service
public class CompletarReservaConKilometrajeUseCase
    implements UseCase<CompletarReservaConKilometrajeCommand, ReservaDto> {

  private final CompletarReservaUseCase completarReservaUseCase;
  private final LecturaKilometrajeRepository lecturaRepository;
  private final Clock reloj;

  public CompletarReservaConKilometrajeUseCase(
      CompletarReservaUseCase completarReservaUseCase,
      LecturaKilometrajeRepository lecturaRepository,
      Clock reloj) {
    this.completarReservaUseCase = completarReservaUseCase;
    this.lecturaRepository = lecturaRepository;
    this.reloj = reloj;
  }

  @Override
  @Transactional
  public ReservaDto execute(CompletarReservaConKilometrajeCommand input) {
    ReservaDto completada =
        completarReservaUseCase.execute(
            new ReservaStaffCommand(input.reservaId(), input.alcance()));
    if (completada.vehiculoId() == null) {
      throw new ValidationException(
          "La reserva no tiene vehículo: no se puede anotar el kilometraje");
    }
    lecturaRepository.guardar(
        LecturaKilometraje.nueva(
            TenantContext.requerido(),
            completada.vehiculoId(),
            completada.id(),
            input.kilometraje(),
            reloj.instant(),
            lecturaRepository.ultimoKilometraje(completada.vehiculoId()).orElse(null)));
    return completada;
  }
}
