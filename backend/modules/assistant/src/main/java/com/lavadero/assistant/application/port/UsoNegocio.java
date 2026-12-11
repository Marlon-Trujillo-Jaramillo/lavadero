package com.lavadero.assistant.application.port;

/** Tokens y llamadas al modelo que gastó una pregunta del negocio (informativo). */
public record UsoNegocio(int entrada, int salida, int llamadas) {

  public static UsoNegocio cero() {
    return new UsoNegocio(0, 0, 0);
  }

  public UsoNegocio mas(UsoNegocio otro) {
    return new UsoNegocio(
        entrada + otro.entrada, salida + otro.salida, llamadas + otro.llamadas);
  }
}
