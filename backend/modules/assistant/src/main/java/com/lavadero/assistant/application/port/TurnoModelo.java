package com.lavadero.assistant.application.port;

/** Un turno de la conversación tal como la recibe el modelo. */
public sealed interface TurnoModelo {

  record Sistema(String texto) implements TurnoModelo {}

  record Usuario(String texto) implements TurnoModelo {}

  record Asistente(String texto) implements TurnoModelo {}
}
