package com.lavadero.assistant.interfaces.rest.dto;

/**
 * Tamaños máximos de lo que entra al asistente: acotan el costo de cada llamada al modelo y lo que
 * un cliente puede mandar en el cuerpo.
 */
public final class AsistenteLimites {

  public static final int MENSAJE_MAX = 500;
  public static final int TEXTO_HISTORIAL_MAX = 1_500;
  public static final int HISTORIAL_MAX = 20;

  private AsistenteLimites() {}
}
