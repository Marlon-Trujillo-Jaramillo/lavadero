package com.lavadero.assistant.application.port;

import java.util.Map;

/**
 * El modelo pide ejecutar {@code nombre} con {@code argumentos}; {@code id} empareja la respuesta.
 */
public record LlamadaHerramienta(String id, String nombre, Map<String, String> argumentos) {

  public String argumento(String clave) {
    String valor = argumentos.get(clave);
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
