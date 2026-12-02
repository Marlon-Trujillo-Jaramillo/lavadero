package com.lavadero.tenant.application.command;

import com.lavadero.tenant.domain.model.Vertical;
import java.util.UUID;

/** {@code vertical} nula significa lavadero (spec 017). */
public record CrearTenantCommand(
    String nombre, String nit, String slug, UUID subscriptionPlanId, Vertical vertical) {

  public CrearTenantCommand {
    vertical = vertical == null ? Vertical.LAVADERO : vertical;
  }
}
