package com.lavadero.assistant.application.port;

import java.util.List;

/** Un turno de la conversación tal como la recibe el modelo (incluye los pasos de herramientas). */
public sealed interface TurnoModelo {

  record Sistema(String texto) implements TurnoModelo {}

  record Usuario(String texto) implements TurnoModelo {}

  record Asistente(String texto, List<LlamadaHerramienta> llamadas) implements TurnoModelo {}

  record ResultadoHerramienta(String idLlamada, String contenido) implements TurnoModelo {}
}
