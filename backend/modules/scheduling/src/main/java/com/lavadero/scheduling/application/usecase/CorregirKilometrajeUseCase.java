package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.CorregirKilometrajeCommand;
import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import com.lavadero.scheduling.domain.repository.LecturaKilometrajeRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Corrige el kilometraje anotado en una reserva. Sin esto, un cero de más ("500000") bloquearía el
 * vehículo: toda lectura posterior sería menor y se rechazaría (spec 035).
 */
@Service
public class CorregirKilometrajeUseCase implements UseCase<CorregirKilometrajeCommand, Void> {

  private final ReservaRepository reservaRepository;
  private final LecturaKilometrajeRepository lecturaRepository;

  public CorregirKilometrajeUseCase(
      ReservaRepository reservaRepository, LecturaKilometrajeRepository lecturaRepository) {
    this.reservaRepository = reservaRepository;
    this.lecturaRepository = lecturaRepository;
  }

  @Override
  @Transactional
  public Void execute(CorregirKilometrajeCommand input) {
    ReservaDelAlcance.cargar(reservaRepository, input.reservaId(), input.alcance());
    LecturaKilometraje lectura =
        lecturaRepository
            .deReserva(input.reservaId())
            .orElseThrow(
                () -> NotFoundException.de("Kilometraje de la reserva", input.reservaId()));
    lecturaRepository.actualizarKilometraje(
        lectura.corregida(
            input.kilometraje(), lecturaRepository.deVehiculos(List.of(lectura.vehiculoId()))));
    return null;
  }
}
