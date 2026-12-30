package com.lavadero.scheduling.interfaces.rest;

import com.lavadero.scheduling.application.command.CompletarReservaConKilometrajeCommand;
import com.lavadero.scheduling.application.command.ConfigurarPlanMantenimientoCommand;
import com.lavadero.scheduling.application.command.CorregirKilometrajeCommand;
import com.lavadero.scheduling.application.command.EstadoMantenimientoQuery;
import com.lavadero.scheduling.application.dto.EstadoMantenimientoDto;
import com.lavadero.scheduling.application.dto.PlanMantenimientoDto;
import com.lavadero.scheduling.application.usecase.CompletarReservaConKilometrajeUseCase;
import com.lavadero.scheduling.application.usecase.ConfigurarPlanMantenimientoUseCase;
import com.lavadero.scheduling.application.usecase.CorregirKilometrajeUseCase;
import com.lavadero.scheduling.application.usecase.ListarEstadoMantenimientoUseCase;
import com.lavadero.scheduling.application.usecase.ListarPlanesMantenimientoUseCase;
import com.lavadero.scheduling.interfaces.rest.dto.CompletarConKilometrajeRequest;
import com.lavadero.scheduling.interfaces.rest.dto.ConfigurarPlanMantenimientoRequest;
import com.lavadero.scheduling.interfaces.rest.dto.ReservaResponse;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mantenimiento preventivo por vehículo. Ver docs/specs/035-mantenimiento-preventivo.md. */
@RestController
public class MantenimientoController {

  private final ConfigurarPlanMantenimientoUseCase configurarPlan;
  private final ListarPlanesMantenimientoUseCase listarPlanes;
  private final ListarEstadoMantenimientoUseCase listarEstado;
  private final CompletarReservaConKilometrajeUseCase completarConKilometraje;
  private final CorregirKilometrajeUseCase corregirKilometraje;

  public MantenimientoController(
      ConfigurarPlanMantenimientoUseCase configurarPlan,
      ListarPlanesMantenimientoUseCase listarPlanes,
      ListarEstadoMantenimientoUseCase listarEstado,
      CompletarReservaConKilometrajeUseCase completarConKilometraje,
      CorregirKilometrajeUseCase corregirKilometraje) {
    this.configurarPlan = configurarPlan;
    this.listarPlanes = listarPlanes;
    this.listarEstado = listarEstado;
    this.completarConKilometraje = completarConKilometraje;
    this.corregirKilometraje = corregirKilometraje;
  }

  @PutMapping("/api/v1/mantenimiento/planes/{servicioId}")
  @PreAuthorize("hasRole('ADMIN_TENANT')")
  public PlanMantenimientoDto configurar(
      @PathVariable UUID servicioId, @Valid @RequestBody ConfigurarPlanMantenimientoRequest r) {
    return configurarPlan.execute(
        new ConfigurarPlanMantenimientoCommand(servicioId, r.intervaloKm(), r.intervaloDias()));
  }

  @GetMapping("/api/v1/mantenimiento/planes")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<PlanMantenimientoDto> planes() {
    return listarPlanes.execute(null);
  }

  @GetMapping("/api/v1/mantenimiento/vehiculos")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<EstadoMantenimientoDto> estado(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @RequestParam(required = false) UUID sucursalId) {
    return listarEstado.execute(
        new EstadoMantenimientoQuery(sucursalId, AlcanceSucursal.de(principal)));
  }

  @PatchMapping("/api/v1/agenda/reservas/{id}/completar-con-kilometraje")
  @PreAuthorize("hasAnyRole('EMPLEADO','ADMIN_SUCURSAL','ADMIN_TENANT')")
  public ReservaResponse completarConKilometraje(
      @PathVariable UUID id,
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody CompletarConKilometrajeRequest r) {
    return ReservaResponse.from(
        completarConKilometraje.execute(
            new CompletarReservaConKilometrajeCommand(
                id, AlcanceSucursal.de(principal), r.kilometraje())));
  }

  @PatchMapping("/api/v1/agenda/reservas/{id}/kilometraje")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public ResponseEntity<Void> corregirKilometraje(
      @PathVariable UUID id,
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody CompletarConKilometrajeRequest r) {
    corregirKilometraje.execute(
        new CorregirKilometrajeCommand(id, AlcanceSucursal.de(principal), r.kilometraje()));
    return ResponseEntity.noContent().build();
  }
}
