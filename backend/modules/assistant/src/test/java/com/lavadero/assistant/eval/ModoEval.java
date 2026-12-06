package com.lavadero.assistant.eval;

import java.util.Locale;

enum ModoEval {
  VIVO,
  GRABAR,
  REPRODUCIR,
  REGLAS;

  static ModoEval desde(String valor) {
    return valueOf(valor.toUpperCase(Locale.ROOT));
  }
}
