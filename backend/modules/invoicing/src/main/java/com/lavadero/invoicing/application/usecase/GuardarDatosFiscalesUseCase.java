package com.lavadero.invoicing.application.usecase;

import com.lavadero.invoicing.application.command.GuardarDatosFiscalesCommand;
import com.lavadero.invoicing.application.dto.DatosFiscalesDto;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.repository.DatosFiscalesRepository;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea o actualiza los datos de facturación. Se cargan con bloqueo: si a la vez se está emitiendo
 * una factura, el consecutivo que conserva {@link DatosFiscales#configurar} es el ya avanzado.
 */
@Service
public class GuardarDatosFiscalesUseCase
    implements UseCase<GuardarDatosFiscalesCommand, DatosFiscalesDto> {

  private final DatosFiscalesRepository repository;
  private final FacturaRepository facturas;
  private final Clock reloj;

  public GuardarDatosFiscalesUseCase(
      DatosFiscalesRepository repository, FacturaRepository facturas, Clock reloj) {
    this.repository = repository;
    this.facturas = facturas;
    this.reloj = reloj;
  }

  @Override
  @Transactional
  public DatosFiscalesDto execute(GuardarDatosFiscalesCommand input) {
    DatosFiscales anteriores = repository.delTenantActualParaActualizar().orElse(null);
    DatosFiscales datos =
        DatosFiscales.configurar(
            TenantContext.requerido(),
            input.nit(),
            input.razonSocial(),
            input.resolucion(),
            input.prefijo(),
            input.rangoDesde(),
            input.rangoHasta(),
            input.porcentajeIva(),
            anteriores,
            facturas.ultimoNumero(
                input.prefijo() == null ? "" : input.prefijo().strip().toUpperCase()),
            reloj.instant());
    return FacturaMapper.toDto(repository.save(datos));
  }
}
