package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.Intencion;

/**
 * Lo que devolvió el modelo al pedirle la intención: el texto crudo, la {@link Intencion} ya leída
 * (nula si el JSON no se pudo leer; entonces {@code problema} dice por qué) y los tokens de uso.
 */
public record RespuestaIntencion(String texto, Intencion intencion, String problema, Uso uso) {

  public RespuestaIntencion {
    uso = uso == null ? Uso.NINGUNO : uso;
  }

  public static RespuestaIntencion leida(String texto, Intencion intencion, Uso uso) {
    return new RespuestaIntencion(texto, intencion, null, uso);
  }

  public static RespuestaIntencion ilegible(String texto, String problema, Uso uso) {
    return new RespuestaIntencion(texto, null, problema, uso);
  }

  public record Uso(int entrada, int salida) {
    public static final Uso NINGUNO = new Uso(0, 0);
  }
}
