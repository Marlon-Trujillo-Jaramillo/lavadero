package com.lavadero.assistant.domain.model;

import java.util.Arrays;
import java.util.Optional;

/** Áreas independientes del negocio que puede consultar el dueño. */
public enum AreaNegocio {
  AGENDA("agenda"),
  INVENTARIO("inventario"),
  COBROS("cobros");

  private final String clave;

  AreaNegocio(String clave) {
    this.clave = clave;
  }

  public String clave() {
    return clave;
  }

  public static Optional<AreaNegocio> deClave(String clave) {
    return Arrays.stream(values()).filter(area -> area.clave.equals(clave)).findFirst();
  }
}
