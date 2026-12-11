package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.AreaNegocio;
import java.util.List;

/** Decisión del supervisor: a qué áreas pasar la pregunta (o que no es de estos agentes). */
public record RutaNegocio(List<AreaNegocio> areas, boolean fueraDeAlcance, UsoNegocio uso) {

  public RutaNegocio {
    areas = areas == null ? List.of() : List.copyOf(areas);
    uso = uso == null ? UsoNegocio.cero() : uso;
  }
}
