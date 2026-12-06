package com.lavadero.identity.interfaces.rest;

import com.lavadero.identity.application.command.CambiarComisionCommand;
import com.lavadero.identity.application.command.CrearEmpleadoCommand;
import com.lavadero.identity.application.dto.EmpleadoDto;
import com.lavadero.identity.application.usecase.CambiarComisionEmpleadoUseCase;
import com.lavadero.identity.application.usecase.CrearEmpleadoUseCase;
import com.lavadero.identity.application.usecase.ListarEmpleadosUseCase;
import com.lavadero.identity.interfaces.rest.dto.CambiarComisionRequest;
import com.lavadero.identity.interfaces.rest.dto.CrearEmpleadoRequest;
import com.lavadero.identity.interfaces.rest.dto.EmpleadoResponse;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administración de staff (rol EMPLEADO) del tenant actual. Antes de esto, la única forma de tener
 * un empleado en el sistema era una fila insertada a mano en la base de datos.
 */
@RestController
public class EmpleadoController {

  private final ListarEmpleadosUseCase listarEmpleadosUseCase;
  private final CrearEmpleadoUseCase crearEmpleadoUseCase;
  private final CambiarComisionEmpleadoUseCase cambiarComisionEmpleadoUseCase;

  public EmpleadoController(
      ListarEmpleadosUseCase listarEmpleadosUseCase,
      CrearEmpleadoUseCase crearEmpleadoUseCase,
      CambiarComisionEmpleadoUseCase cambiarComisionEmpleadoUseCase) {
    this.listarEmpleadosUseCase = listarEmpleadosUseCase;
    this.crearEmpleadoUseCase = crearEmpleadoUseCase;
    this.cambiarComisionEmpleadoUseCase = cambiarComisionEmpleadoUseCase;
  }

  /** Porcentaje de comisión del empleado (spec 022). ADMIN_SUCURSAL solo los de su sucursal. */
  @PatchMapping("/api/v1/empleados/{id}/comision")
  @PreAuthorize("hasAnyRole('ADMIN_TENANT','ADMIN_SUCURSAL')")
  public EmpleadoResponse cambiarComision(
      @PathVariable UUID id,
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody CambiarComisionRequest request) {
    return EmpleadoResponse.from(
        cambiarComisionEmpleadoUseCase.execute(
            new CambiarComisionCommand(id, request.porcentaje(), AlcanceSucursal.de(principal))));
  }

  @GetMapping("/api/v1/empleados")
  @PreAuthorize("hasAnyRole('ADMIN_TENANT','ADMIN_SUCURSAL')")
  public List<EmpleadoResponse> listar(@AuthenticationPrincipal PrincipalAutenticado principal) {
    return listarEmpleadosUseCase.execute(AlcanceSucursal.de(principal)).stream()
        .map(EmpleadoResponse::from)
        .toList();
  }

  @PostMapping("/api/v1/empleados")
  @PreAuthorize("hasRole('ADMIN_TENANT') or hasSucursal(#request.sucursalId())")
  public ResponseEntity<EmpleadoResponse> crear(@Valid @RequestBody CrearEmpleadoRequest request) {
    EmpleadoDto creado =
        crearEmpleadoUseCase.execute(
            new CrearEmpleadoCommand(
                request.email(), request.password(), request.nombre(), request.sucursalId()));
    return ResponseEntity.created(URI.create("/api/v1/empleados/" + creado.id()))
        .body(EmpleadoResponse.from(creado));
  }
}
