package com.lavadero.assistant.application.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lo que devolvió la base para una pregunta del dueño (spec 030): columnas, filas con valores ya
 * presentables (números a 2 decimales, fechas yyyy-MM-dd) y si se cortó en el límite de filas.
 *
 * @param tipos uno por columna: {@code decimal}, {@code entero} o {@code texto}. La pantalla los
 *     necesita porque en la web un {@code 80000.00} del JSON llega como entero y no se puede saber
 *     si era dinero.
 */
public record ResultadoConsulta(
    List<String> columnas, List<String> tipos, List<List<Object>> filas, boolean truncado) {

  public ResultadoConsulta {
    columnas = List.copyOf(columnas);
    tipos = List.copyOf(tipos);
    filas = filas.stream().map(f -> Collections.unmodifiableList(new ArrayList<>(f))).toList();
  }
}
