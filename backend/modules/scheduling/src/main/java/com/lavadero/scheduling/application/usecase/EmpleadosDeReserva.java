package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.EmpleadoDeAgenda;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.service.DisponibilidadService;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Reglas del empleado asignado compartidas por crear, reasignar y listar reservas (spec 022). */
final class EmpleadosDeReserva {

  static final String MENSAJE_OCUPADO =
      "Esa persona ya tiene una cita a esa hora. Elige otro horario u otra persona.";

  private EmpleadosDeReserva() {}

  /**
   * El empleado tiene que estar activo y trabajar en la sucursal. Si no, 404: no confirma que el id
   * exista (puede ser de otra sucursal o de otro tenant).
   */
  static EmpleadoDeAgenda exigirDeSucursal(
      EmpleadoAgendaRepository empleados, UUID empleadoId, UUID sucursalId) {
    return empleados
        .buscarActivo(empleadoId)
        .filter(e -> e.trabajaEn(sucursalId))
        .orElseThrow(() -> NotFoundException.de("Empleado", empleadoId));
  }

  static void exigirLibre(
      UUID empleadoId, List<Reserva> activas, Instant inicio, Instant fin, UUID excluida) {
    if (!DisponibilidadService.empleadoLibre(empleadoId, activas, inicio, fin, excluida)) {
      throw new ValidationException(MENSAJE_OCUPADO);
    }
  }

  static ReservaDto conNombre(ReservaDto dto, EmpleadoAgendaRepository empleados) {
    return conNombres(List.of(dto), empleados).getFirst();
  }

  /** Llena {@code empleadoNombre} con una sola consulta para toda la lista. */
  static List<ReservaDto> conNombres(
      List<ReservaDto> reservas, EmpleadoAgendaRepository empleados) {
    List<UUID> ids =
        reservas.stream().map(ReservaDto::empleadoId).filter(Objects::nonNull).distinct().toList();
    if (ids.isEmpty()) {
      return reservas;
    }
    Map<UUID, String> nombres = empleados.nombres(ids);
    return reservas.stream()
        .map(r -> r.empleadoId() == null ? r : r.conEmpleadoNombre(nombres.get(r.empleadoId())))
        .toList();
  }
}
