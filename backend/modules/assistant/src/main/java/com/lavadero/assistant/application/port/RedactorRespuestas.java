package com.lavadero.assistant.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Redacta la respuesta a una pregunta usando SOLO los fragmentos dados, y dice cuáles usó (números
 * desde 1). Vacío si el modelo no está disponible o falla: entonces se responde con el fragmento
 * tal cual.
 */
public interface RedactorRespuestas {

  /**
   * @param erroresPrevios por qué la respuesta anterior no sirvió (vacío en el primer intento)
   */
  Optional<RespuestaConCitas> redactar(
      String pregunta, List<String> fragmentos, List<String> erroresPrevios);

  record RespuestaConCitas(String respuesta, List<Integer> fuentes) {}
}
