package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.ConsultaDatosRechazada;

/**
 * Capa 2 de la spec 030: revisa con un analizador de SQL que la consulta del modelo sea un único
 * SELECT sobre las vistas permitidas, con funciones de una lista cerrada, y le pone el límite de
 * filas.
 */
public interface ValidadorConsultas {

  /** Máximo de filas que puede pedir una consulta. */
  int LIMITE_FILAS = 200;

  /**
   * @return el SQL listo para ejecutar (con {@code LIMIT} ≤ {@link #LIMITE_FILAS})
   * @throws ConsultaDatosRechazada si algo no está permitido
   */
  String validar(String sql);
}
