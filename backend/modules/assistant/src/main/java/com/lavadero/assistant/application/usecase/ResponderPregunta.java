package com.lavadero.assistant.application.usecase;

/** Responde una pregunta del cliente con la base de conocimiento del negocio (spec 029). */
@FunctionalInterface
public interface ResponderPregunta {

  /**
   * @param conIa si se puede llamar al modelo para redactar; sin él se responde con el fragmento
   *     tal cual
   */
  String responder(String pregunta, boolean conIa);
}
