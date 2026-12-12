package com.lavadero.assistant.application.dto;

import com.lavadero.assistant.application.port.UsoNegocio;
import java.util.List;

public record RespuestaNegocioDto(
    String texto,
    List<String> areas,
    String motor,
    boolean fueraDeAlcance,
    int rechazadas,
    UsoNegocio uso) {

  public static final String MOTOR_GRAFO = "grafo";
  public static final String MOTOR_REGLAS = "reglas";
}
