package com.lavadero.scheduling.interfaces.rest;

import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.scheduling.application.usecase.BuscarHorariosLibresUseCase;
import com.lavadero.scheduling.application.usecase.ListarProfesionalesUseCase;
import com.lavadero.scheduling.interfaces.rest.dto.ProfesionalResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lo que el cliente consulta para reservar: con quién (empleados de la sucursal) y a qué hora
 * (horarios libres, opcionalmente de un empleado). Spec 022.
 */
@RestController
public class DisponibilidadController {

  private final ListarProfesionalesUseCase listarProfesionalesUseCase;
  private final BuscarHorariosLibresUseCase buscarHorariosLibresUseCase;

  public DisponibilidadController(
      ListarProfesionalesUseCase listarProfesionalesUseCase,
      BuscarHorariosLibresUseCase buscarHorariosLibresUseCase) {
    this.listarProfesionalesUseCase = listarProfesionalesUseCase;
    this.buscarHorariosLibresUseCase = buscarHorariosLibresUseCase;
  }

  @GetMapping("/api/v1/agenda/profesionales")
  @PreAuthorize("hasAnyRole('CLIENTE','EMPLEADO','ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<ProfesionalResponse> profesionales(@RequestParam UUID sucursalId) {
    return listarProfesionalesUseCase.execute(sucursalId).stream()
        .map(ProfesionalResponse::from)
        .toList();
  }

  /** {@code fecha} es un día de Colombia (yyyy-MM-dd); {@code empleadoId} opcional. */
  @GetMapping("/api/v1/agenda/horarios-libres")
  @PreAuthorize("hasAnyRole('CLIENTE','EMPLEADO','ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<Instant> horariosLibres(
      @RequestParam UUID sucursalId,
      @RequestParam UUID servicioId,
      @RequestParam LocalDate fecha,
      @RequestParam(required = false) UUID empleadoId) {
    return buscarHorariosLibresUseCase.execute(
        new HorariosLibresQuery(sucursalId, servicioId, fecha, empleadoId));
  }
}
