package com.lavadero.assistant.eval;

import java.util.Locale;

enum ModoEval {
  VIVO,
  GRABAR,
  REPRODUCIR,
  REGLAS,
  /** El grafo de Python local (spec 027); sin el modelo de Java, para medir solo el grafo. */
  GRAFO;

  static ModoEval desde(String valor) {
    return valueOf(valor.toUpperCase(Locale.ROOT));
  }
}
