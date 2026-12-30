package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LecturaKilometrajeRepository {

  LecturaKilometraje guardar(LecturaKilometraje lectura);

  /** Reemplaza el kilometraje de una lectura ya guardada. */
  void actualizarKilometraje(LecturaKilometraje lectura);

  /** La lectura anotada al completar esa reserva. */
  Optional<LecturaKilometraje> deReserva(UUID reservaId);

  /** El kilometraje más reciente anotado para el vehículo. */
  Optional<Integer> ultimoKilometraje(UUID vehiculoId);

  List<LecturaKilometraje> deVehiculos(Collection<UUID> vehiculoIds);
}
