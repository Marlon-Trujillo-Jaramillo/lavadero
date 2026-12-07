package com.lavadero.assistant.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Convierte textos en vectores de significado (embeddings) con el modelo local del servicio Python
 * (spec 029). Vacío cuando no está configurado o no responde: la búsqueda sigue solo por texto.
 */
public interface Vectorizador {

  Optional<List<float[]>> vectorizar(List<String> textos);
}
