package com.lavadero.invoicing.infrastructure.contratos;

import com.lavadero.contracts.invoicing.ServiciosPorFacturar;
import com.lavadero.invoicing.application.command.PorFacturarQuery;
import com.lavadero.invoicing.application.usecase.ListarPorFacturarUseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Expone {@link ListarPorFacturarUseCase} por el contrato compartido, sin el nombre del cliente.
 */
@Component
class ServiciosPorFacturarAdapter implements ServiciosPorFacturar {

  private final ListarPorFacturarUseCase porFacturar;

  ServiciosPorFacturarAdapter(ListarPorFacturarUseCase porFacturar) {
    this.porFacturar = porFacturar;
  }

  @Override
  public List<ServicioPorFacturar> listar(AlcanceSucursal alcance, int dias) {
    return porFacturar.execute(new PorFacturarQuery(alcance, dias)).stream()
        .map(r -> new ServicioPorFacturar(r.fecha(), r.servicio(), r.precio()))
        .toList();
  }
}
