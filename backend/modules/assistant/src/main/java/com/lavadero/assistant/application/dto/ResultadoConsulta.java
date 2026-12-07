package com.lavadero.assistant.application.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lo que devolvió la base para una pregunta del dueño (spec 030): columnas, filas con valores ya
 * presentables (números a 2 decimales, fechas yyyy-MM-dd) y si se cortó en el límite de filas.
 */
public record ResultadoConsulta(List<String> columnas, List<List<Object>> filas, boolean truncado) {

  public ResultadoConsulta {
    columnas = List.copyOf(columnas);
    filas = filas.stream().map(f -> Collections.unmodifiableList(new ArrayList<>(f))).toList();
  }
}
