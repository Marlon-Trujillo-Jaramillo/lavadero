package com.lavadero.tenant.application.dto;

import com.lavadero.tenant.domain.model.Tenant;
import java.util.UUID;

/** Vista pública/resumida de un tenant: nada sensible (ni NIT, ni plan, ni estado interno). */
public record TenantResumenDto(UUID id, String slug, String nombre, String vertical) {

  public static TenantResumenDto de(Tenant tenant) {
    return new TenantResumenDto(
        tenant.getId(), tenant.getSlug(), tenant.getNombre(), tenant.getVertical().name());
  }
}
