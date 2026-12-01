package com.lavadero.invoicing.application.usecase;

import com.lavadero.invoicing.application.command.ListarFacturasQuery;
import com.lavadero.invoicing.application.dto.FacturaDto;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Facturas más recientes primero; un ADMIN_SUCURSAL ve solo las de su sucursal. */
@Service
public class ListarFacturasUseCase implements UseCase<ListarFacturasQuery, List<FacturaDto>> {

  private final FacturaRepository facturaRepository;

  public ListarFacturasUseCase(FacturaRepository facturaRepository) {
    this.facturaRepository = facturaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public List<FacturaDto> execute(ListarFacturasQuery input) {
    return facturaRepository
        .recientes(input.alcance().resolverFiltro(null), input.limite())
        .stream()
        .map(FacturaMapper::toDto)
        .toList();
  }
}
