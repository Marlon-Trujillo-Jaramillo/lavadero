package com.lavadero.scheduling.application.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Lo que la web pública de un negocio puede mostrar sin sesión (spec 020, Fase 1): nombre,
 * vertical, horario, servicios activos y sucursales con dirección. Nada más: ni ids internos del
 * tenant o de las sucursales, ni capacidad, ni clientes, ni empleados.
 */
public record NegocioPublicoDto(
    String slug,
    String nombre,
    String vertical,
    String apertura,
    String cierre,
    List<Servicio> servicios,
    List<Sucursal> sucursales) {

  /** {@code id} se expone para enlazar "reservar este servicio" en la Fase 2. */
  public record Servicio(
      UUID id,
      String nombre,
      String descripcion,
      int duracionMinutos,
      BigDecimal precio,
      String moneda) {}

  public record Sucursal(String nombre, String direccion) {}
}
