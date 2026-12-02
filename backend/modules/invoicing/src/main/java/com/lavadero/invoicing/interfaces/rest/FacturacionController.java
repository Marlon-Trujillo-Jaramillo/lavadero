package com.lavadero.invoicing.interfaces.rest;

import com.lavadero.invoicing.application.command.FacturarReservaCommand;
import com.lavadero.invoicing.application.command.ListarFacturasQuery;
import com.lavadero.invoicing.application.command.PorFacturarQuery;
import com.lavadero.invoicing.application.dto.DatosFiscalesDto;
import com.lavadero.invoicing.application.dto.FacturaDto;
import com.lavadero.invoicing.application.dto.ReservaPorFacturarDto;
import com.lavadero.invoicing.application.port.EmisorFacturas;
import com.lavadero.invoicing.application.usecase.FacturarReservaUseCase;
import com.lavadero.invoicing.application.usecase.GuardarDatosFiscalesUseCase;
import com.lavadero.invoicing.application.usecase.ListarFacturasUseCase;
import com.lavadero.invoicing.application.usecase.ListarPorFacturarUseCase;
import com.lavadero.invoicing.application.usecase.ObtenerDatosFiscalesUseCase;
import com.lavadero.invoicing.interfaces.rest.dto.EstadoFacturacionResponse;
import com.lavadero.invoicing.interfaces.rest.dto.FacturarRequest;
import com.lavadero.invoicing.interfaces.rest.dto.GuardarDatosFiscalesRequest;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FacturacionController {

  static final int DIAS_POR_FACTURAR_DEFECTO = 30;
  static final int DIAS_POR_FACTURAR_MAXIMO = 90;
  static final int LIMITE_FACTURAS = 100;

  private final ObtenerDatosFiscalesUseCase obtenerDatosFiscales;
  private final GuardarDatosFiscalesUseCase guardarDatosFiscales;
  private final FacturarReservaUseCase facturarReserva;
  private final ListarFacturasUseCase listarFacturas;
  private final ListarPorFacturarUseCase listarPorFacturar;
  private final EmisorFacturas emisor;

  public FacturacionController(
      ObtenerDatosFiscalesUseCase obtenerDatosFiscales,
      GuardarDatosFiscalesUseCase guardarDatosFiscales,
      FacturarReservaUseCase facturarReserva,
      ListarFacturasUseCase listarFacturas,
      ListarPorFacturarUseCase listarPorFacturar,
      EmisorFacturas emisor) {
    this.obtenerDatosFiscales = obtenerDatosFiscales;
    this.guardarDatosFiscales = guardarDatosFiscales;
    this.facturarReserva = facturarReserva;
    this.listarFacturas = listarFacturas;
    this.listarPorFacturar = listarPorFacturar;
    this.emisor = emisor;
  }

  @GetMapping("/api/v1/facturacion")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public EstadoFacturacionResponse estado() {
    return new EstadoFacturacionResponse(
        obtenerDatosFiscales.execute(null).orElse(null), emisor.nombre());
  }

  /** Datos fiscales y resolución de numeración: solo el dueño del lavadero. */
  @PutMapping("/api/v1/facturacion/datos-fiscales")
  @PreAuthorize("hasRole('ADMIN_TENANT')")
  public DatosFiscalesDto guardarDatosFiscales(
      @Valid @RequestBody GuardarDatosFiscalesRequest request) {
    return guardarDatosFiscales.execute(request.toCommand());
  }

  @GetMapping("/api/v1/facturacion/por-facturar")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<ReservaPorFacturarDto> porFacturar(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @RequestParam(required = false) Integer dias) {
    int diasEfectivos =
        Math.clamp(dias == null ? DIAS_POR_FACTURAR_DEFECTO : dias, 1, DIAS_POR_FACTURAR_MAXIMO);
    return listarPorFacturar.execute(
        new PorFacturarQuery(AlcanceSucursal.de(principal), diasEfectivos));
  }

  @GetMapping("/api/v1/facturacion/facturas")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public List<FacturaDto> facturas(@AuthenticationPrincipal PrincipalAutenticado principal) {
    return listarFacturas.execute(
        new ListarFacturasQuery(AlcanceSucursal.de(principal), LIMITE_FACTURAS));
  }

  /**
   * Factura (o reintenta, con el mismo número) el servicio de una reserva completada. Con cuerpo, a
   * nombre del cliente; sin cuerpo, a consumidor final.
   */
  @PostMapping("/api/v1/facturacion/reservas/{reservaId}")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public FacturaDto facturar(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @PathVariable UUID reservaId,
      @Valid @RequestBody(required = false) FacturarRequest cliente) {
    return facturarReserva.execute(
        new FacturarReservaCommand(
            reservaId, AlcanceSucursal.de(principal), cliente == null ? null : cliente.toDomain()));
  }
}
