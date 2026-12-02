package com.lavadero.tenant.application.usecase;

import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.domain.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El negocio del usuario autenticado (tomado del token, no de lo que diga el cliente), con su
 * vertical para que las apps elijan sus palabras (spec 017). Un SUPER_ADMIN no tiene negocio: 404.
 */
@Service
public class ObtenerNegocioActualUseCase implements UseCase<Void, TenantResumenDto> {

  private final TenantRepository tenantRepository;

  public ObtenerNegocioActualUseCase(TenantRepository tenantRepository) {
    this.tenantRepository = tenantRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public TenantResumenDto execute(Void input) {
    return TenantContext.get()
        .flatMap(tenantRepository::findById)
        .map(TenantResumenDto::de)
        .orElseThrow(() -> NotFoundException.de("Tenant", "actual"));
  }
}
