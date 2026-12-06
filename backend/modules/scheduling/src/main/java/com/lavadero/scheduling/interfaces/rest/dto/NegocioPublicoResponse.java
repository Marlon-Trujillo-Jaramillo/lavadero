package com.lavadero.scheduling.interfaces.rest.dto;

import com.lavadero.scheduling.application.dto.NegocioPublicoDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Respuesta de {@code GET /api/v1/publico/negocios/{slug}} (spec 020, Fase 1). */
public record NegocioPublicoResponse(
    String slug,
    String nombre,
    String vertical,
    String apertura,
    String cierre,
    List<ServicioPublico> servicios,
    List<SucursalPublica> sucursales) {

  public record ServicioPublico(
      UUID id,
      String nombre,
      String descripcion,
      int duracionMinutos,
      BigDecimal precio,
      String moneda) {}

  public record SucursalPublica(String nombre, String direccion) {}

  public static NegocioPublicoResponse from(NegocioPublicoDto dto) {
    return new NegocioPublicoResponse(
        dto.slug(),
        dto.nombre(),
        dto.vertical(),
        dto.apertura(),
        dto.cierre(),
        dto.servicios().stream()
            .map(
                s ->
                    new ServicioPublico(
                        s.id(),
                        s.nombre(),
                        s.descripcion(),
                        s.duracionMinutos(),
                        s.precio(),
                        s.moneda()))
            .toList(),
        dto.sucursales().stream()
            .map(s -> new SucursalPublica(s.nombre(), s.direccion()))
            .toList());
  }
}
