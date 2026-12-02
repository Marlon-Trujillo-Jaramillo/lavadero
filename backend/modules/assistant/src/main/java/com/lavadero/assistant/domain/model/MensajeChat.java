package com.lavadero.assistant.domain.model;

import java.util.Objects;

/**
 * Un mensaje de la conversación tal como la ve el cliente (sin pasos internos de la IA). {@code
 * firma}: la que el servidor puso a una respuesta del asistente; null en los del cliente.
 */
public record MensajeChat(Autor autor, String texto, String firma) {

  public enum Autor {
    CLIENTE,
    ASISTENTE
  }

  public MensajeChat {
    Objects.requireNonNull(autor, "autor");
    texto = texto == null ? "" : texto.strip();
  }

  public MensajeChat(Autor autor, String texto) {
    this(autor, texto, null);
  }

  public boolean esDelCliente() {
    return autor == Autor.CLIENTE;
  }
}
