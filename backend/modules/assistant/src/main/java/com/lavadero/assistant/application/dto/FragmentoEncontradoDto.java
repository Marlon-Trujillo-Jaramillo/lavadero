package com.lavadero.assistant.application.dto;

import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import java.util.UUID;

/** Lo que muestra "Probar una pregunta": el fragmento y por qué rama llegó. */
public record FragmentoEncontradoDto(
    UUID documentoId, String titulo, String texto, double puntaje, String encontradoPor) {

  public static FragmentoEncontradoDto de(FragmentoRecuperado f) {
    String rama =
        f.posicionTexto() != null && f.posicionVector() != null
            ? "AMBAS"
            : f.posicionTexto() != null ? "TEXTO" : "VECTOR";
    return new FragmentoEncontradoDto(f.documentoId(), f.titulo(), f.texto(), f.puntaje(), rama);
  }
}
