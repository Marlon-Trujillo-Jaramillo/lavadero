package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.AreaNegocio;
import java.util.List;

/** Texto de un trabajador y los ids de las filas de su foto en las que se apoya. */
public record RespuestaArea(AreaNegocio area, String texto, List<String> citas) {

  public RespuestaArea {
    citas = citas == null ? List.of() : List.copyOf(citas);
  }
}
