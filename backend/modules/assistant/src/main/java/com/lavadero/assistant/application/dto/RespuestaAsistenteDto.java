package com.lavadero.assistant.application.dto;

/** {@code motor}: "ia" si respondió el modelo, "reglas" si respondió el respaldo sin IA. */
public record RespuestaAsistenteDto(String texto, String motor) {

  public static final String MOTOR_IA = "ia";
  public static final String MOTOR_REGLAS = "reglas";
}
