package com.lavadero.assistant.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Un modelo de lenguaje con uso de herramientas (hoy: Groq, API compatible con OpenAI). Devuelve
 * vacío cuando no está configurado o no responde (sin llave, cuota agotada, error de red): el caso
 * de uso cae entonces al motor de reglas y el cliente siempre recibe respuesta.
 */
public interface ModeloConversacional {

  Optional<PasoModelo> siguientePaso(
      List<TurnoModelo> conversacion, List<Herramienta> herramientas);
}
