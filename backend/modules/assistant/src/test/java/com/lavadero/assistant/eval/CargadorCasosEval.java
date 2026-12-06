package com.lavadero.assistant.eval;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

final class CargadorCasosEval {

  private CargadorCasosEval() {}

  static List<CasoEval> cargar(Path archivo) throws IOException {
    CasoEval[] casos = new ObjectMapper().readValue(archivo.toFile(), CasoEval[].class);
    return List.of(casos);
  }
}
