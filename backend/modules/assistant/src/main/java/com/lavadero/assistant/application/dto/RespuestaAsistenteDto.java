package com.lavadero.assistant.application.dto;

/**
 * {@code motor}: "ia" si respondió el modelo, "grafo" si respondió el grafo o "reglas" si respondió
 * el respaldo sin IA. {@code firma}: prueba de que el texto lo escribió el servidor (ver {@code
 * FirmaTurnos}).
 */
public record RespuestaAsistenteDto(String texto, String motor, String firma) {

  public static final String MOTOR_IA = "ia";
  public static final String MOTOR_GRAFO = "grafo";
  public static final String MOTOR_REGLAS = "reglas";
}
