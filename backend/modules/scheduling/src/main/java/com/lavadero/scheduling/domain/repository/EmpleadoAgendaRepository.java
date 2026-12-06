package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.EmpleadoDeAgenda;
import com.lavadero.scheduling.domain.model.PorcentajeComision;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Empleados (rol EMPLEADO) vistos desde la agenda. Viven en {@code usuario} (identity-access), así
 * que se leen por SQL directo, igual que {@link ContactoClienteRepository}; RLS acota todo al
 * tenant actual.
 */
public interface EmpleadoAgendaRepository {

  /**
   * Empleado ACTIVO con ese id; vacío si no existe, no es empleado, está inactivo o es de otro
   * tenant.
   */
  Optional<EmpleadoDeAgenda> buscarActivo(UUID empleadoId);

  /** Empleados ACTIVOS de una sucursal, por nombre. */
  List<EmpleadoDeAgenda> listarActivosDeSucursal(UUID sucursalId);

  /** Nombre de cada empleado (activo o no); los ids que no existen no aparecen. */
  Map<UUID, String> nombres(Collection<UUID> empleadoIds);

  /** Porcentaje vigente del empleado (activo o no); vacío si no existe en el tenant. */
  Optional<PorcentajeComision> porcentajeDe(UUID empleadoId);
}
