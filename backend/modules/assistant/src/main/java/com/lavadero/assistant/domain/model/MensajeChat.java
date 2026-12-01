package com.lavadero.assistant.domain.model;

import java.util.Objects;

/** Un mensaje de la conversación tal como la ve el cliente (sin pasos internos de la IA). */
public record MensajeChat(Autor autor, String texto) {

  public enum Autor {
    CLIENTE,
    ASISTENTE
  }

  public MensajeChat {
    Objects.requireNonNull(autor, "autor");
    texto = texto == null ? "" : texto.strip();
  }

  public boolean esDelCliente() {
    return autor == Autor.CLIENTE;
  }
}
