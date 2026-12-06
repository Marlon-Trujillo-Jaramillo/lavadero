package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.dto.ProfesionalDto;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Empleados activos de una sucursal para que el cliente elija con quién reservar. Solo id y nombre:
 * nada de correo, estado ni comisión (spec 022). Una sucursal de otro tenant da lista vacía (RLS).
 */
@Service
public class ListarProfesionalesUseCase implements UseCase<UUID, List<ProfesionalDto>> {

  private final EmpleadoAgendaRepository empleadoAgendaRepository;

  public ListarProfesionalesUseCase(EmpleadoAgendaRepository empleadoAgendaRepository) {
    this.empleadoAgendaRepository = empleadoAgendaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public List<ProfesionalDto> execute(UUID sucursalId) {
    return empleadoAgendaRepository.listarActivosDeSucursal(sucursalId).stream()
        .map(e -> new ProfesionalDto(e.id(), e.nombre()))
        .toList();
  }
}
