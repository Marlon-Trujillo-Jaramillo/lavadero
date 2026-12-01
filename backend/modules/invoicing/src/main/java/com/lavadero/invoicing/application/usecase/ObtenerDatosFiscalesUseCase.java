package com.lavadero.invoicing.application.usecase;

import com.lavadero.invoicing.application.dto.DatosFiscalesDto;
import com.lavadero.invoicing.domain.repository.DatosFiscalesRepository;
import com.lavadero.shared.application.UseCase;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Los datos de facturación del lavadero; vacío = todavía no configura la facturación. */
@Service
public class ObtenerDatosFiscalesUseCase implements UseCase<Void, Optional<DatosFiscalesDto>> {

  private final DatosFiscalesRepository repository;

  public ObtenerDatosFiscalesUseCase(DatosFiscalesRepository repository) {
    this.repository = repository;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<DatosFiscalesDto> execute(Void input) {
    return repository.delTenantActual().map(FacturaMapper::toDto);
  }
}
