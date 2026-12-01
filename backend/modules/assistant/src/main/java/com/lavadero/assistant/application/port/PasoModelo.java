package com.lavadero.assistant.application.port;

import java.util.List;

/** Lo que responde el modelo en un paso: o un texto final, o herramientas que quiere ejecutar. */
public record PasoModelo(String texto, List<LlamadaHerramienta> llamadas) {

  public PasoModelo {
    llamadas = llamadas == null ? List.of() : List.copyOf(llamadas);
  }

  public boolean pideHerramientas() {
    return !llamadas.isEmpty();
  }
}
