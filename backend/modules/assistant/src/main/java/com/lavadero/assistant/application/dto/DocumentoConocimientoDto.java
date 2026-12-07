package com.lavadero.assistant.application.dto;

import com.lavadero.assistant.domain.model.ResumenDocumento;
import java.time.Instant;
import java.util.UUID;

public record DocumentoConocimientoDto(
    UUID id,
    String titulo,
    String categoria,
    String contenido,
    boolean activo,
    int fragmentos,
    int fragmentosSinVector,
    Instant actualizadoEn) {

  public static DocumentoConocimientoDto de(ResumenDocumento r) {
    var d = r.documento();
    return new DocumentoConocimientoDto(
        d.getId(),
        d.getTitulo(),
        d.getCategoria().name(),
        d.getContenido(),
        d.isActivo(),
        r.fragmentos(),
        r.fragmentosSinVector(),
        d.getActualizadoEn());
  }
}
