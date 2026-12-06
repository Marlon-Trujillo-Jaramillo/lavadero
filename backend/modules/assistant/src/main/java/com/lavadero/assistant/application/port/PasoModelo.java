package com.lavadero.assistant.application.port;

import java.util.List;

/** Lo que responde el modelo en un paso: o un texto final, o herramientas que quiere ejecutar. */
public record PasoModelo(String texto, List<LlamadaHerramienta> llamadas, Uso uso) {

  public PasoModelo(String texto, List<LlamadaHerramienta> llamadas) {
    this(texto, llamadas, Uso.NINGUNO);
  }

  public PasoModelo {
    llamadas = llamadas == null ? List.of() : List.copyOf(llamadas);
    uso = uso == null ? Uso.NINGUNO : uso;
  }

  public record Uso(int entrada, int salida) {
    public static final Uso NINGUNO = new Uso(0, 0);
  }

  public boolean pideHerramientas() {
    return !llamadas.isEmpty();
  }
}
