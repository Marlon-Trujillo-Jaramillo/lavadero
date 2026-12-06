package com.lavadero.assistant.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Un modelo de lenguaje que entiende lo que quiere el cliente (hoy: Groq, API compatible con
 * OpenAI). Solo devuelve una {@link Intencion}: no ejecuta nada ni redacta la respuesta. Devuelve
 * vacío cuando no está configurado o no responde (sin llave, cuota agotada, error de red): el caso
 * de uso cae entonces al motor de reglas y el cliente siempre recibe respuesta.
 */
public interface ModeloConversacional {

  /**
   * @param nombresServicios el catálogo del negocio por nombre: es lo único que el modelo puede
   *     elegir como servicio (no ve ids)
   */
  Optional<RespuestaIntencion> intencion(
      List<TurnoModelo> conversacion, List<String> nombresServicios);
}
