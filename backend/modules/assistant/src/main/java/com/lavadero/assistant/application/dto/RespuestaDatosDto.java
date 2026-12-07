package com.lavadero.assistant.application.dto;

import java.util.List;

/**
 * Respuesta a una pregunta sobre los números del negocio (spec 030).
 *
 * @param tipo {@code resultado}, {@code sin_respuesta}, {@code no_pude} o {@code no_disponible}
 * @param tipos uno por columna: {@code decimal}, {@code entero} o {@code texto}
 * @param sql la consulta que se ejecutó (solo en {@code resultado})
 * @param mensaje texto para el dueño cuando no hay resultado
 */
public record RespuestaDatosDto(
    String tipo,
    String titulo,
    List<String> columnas,
    List<String> tipos,
    List<List<Object>> filas,
    String sql,
    boolean truncado,
    String mensaje) {

  public static RespuestaDatosDto sinResultado(String tipo, String mensaje) {
    return new RespuestaDatosDto(tipo, null, List.of(), List.of(), List.of(), null, false, mensaje);
  }
}
