package com.lavadero.scheduling.interfaces.rest;

import com.lavadero.scheduling.application.command.ComisionesQuery;
import com.lavadero.scheduling.application.command.ResumenVentasQuery;
import com.lavadero.scheduling.application.usecase.ObtenerComisionesUseCase;
import com.lavadero.scheduling.application.usecase.ObtenerResumenVentasUseCase;
import com.lavadero.scheduling.interfaces.rest.dto.ComisionesResponse;
import com.lavadero.scheduling.interfaces.rest.dto.ResumenVentasResponse;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReporteController {

  private final ObtenerResumenVentasUseCase obtenerResumenVentasUseCase;
  private final ObtenerComisionesUseCase obtenerComisionesUseCase;

  public ReporteController(
      ObtenerResumenVentasUseCase obtenerResumenVentasUseCase,
      ObtenerComisionesUseCase obtenerComisionesUseCase) {
    this.obtenerResumenVentasUseCase = obtenerResumenVentasUseCase;
    this.obtenerComisionesUseCase = obtenerComisionesUseCase;
  }

  /**
   * Comisiones por empleado de las reservas COMPLETADA entre {@code desde} y {@code hasta} (ISO
   * date, ambos inclusive), mismas reglas de rango y alcance que el resumen (spec 022).
   */
  @GetMapping("/api/v1/agenda/reportes/comisiones")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public ComisionesResponse comisiones(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @RequestParam LocalDate desde,
      @RequestParam LocalDate hasta,
      @RequestParam(required = false) UUID sucursalId) {
    return ComisionesResponse.from(
        obtenerComisionesUseCase.execute(
            new ComisionesQuery(
                FechasConsulta.inicioDelDia(desde, "desde"),
                FechasConsulta.finDelDia(hasta, "hasta"),
                sucursalId,
                AlcanceSucursal.de(principal))));
  }

  /**
   * Resumen de ventas (reservas COMPLETADA) del tenant actual entre {@code desde} y {@code hasta}
   * (ISO date, ambos inclusive: el día `hasta` completo se incluye). Rango máximo 366 días y {@code
   * desde <= hasta} (400 si no). {@code sucursalId} opcional filtra por sucursal; un ADMIN_SUCURSAL
   * siempre ve solo la suya.
   */
  @GetMapping("/api/v1/agenda/reportes/resumen")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public ResumenVentasResponse resumen(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @RequestParam LocalDate desde,
      @RequestParam LocalDate hasta,
      @RequestParam(required = false) UUID sucursalId) {
    var desdeInstant = FechasConsulta.inicioDelDia(desde, "desde");
    var hastaInstant = FechasConsulta.finDelDia(hasta, "hasta");
    return ResumenVentasResponse.from(
        obtenerResumenVentasUseCase.execute(
            new ResumenVentasQuery(
                desdeInstant, hastaInstant, sucursalId, AlcanceSucursal.de(principal))));
  }
}
