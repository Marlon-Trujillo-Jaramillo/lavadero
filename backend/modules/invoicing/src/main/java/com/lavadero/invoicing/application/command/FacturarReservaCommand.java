package com.lavadero.invoicing.application.command;

import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/**
 * {@code alcance} del JWT: un ADMIN_SUCURSAL solo factura servicios de su sucursal. {@code
 * adquirente} null = consumidor final; solo cuenta en la primera emisión (un reintento conserva los
 * datos con que se creó la factura).
 */
public record FacturarReservaCommand(
    UUID reservaId, AlcanceSucursal alcance, Adquirente adquirente) {

  public FacturarReservaCommand(UUID reservaId, AlcanceSucursal alcance) {
    this(reservaId, alcance, null);
  }
}
