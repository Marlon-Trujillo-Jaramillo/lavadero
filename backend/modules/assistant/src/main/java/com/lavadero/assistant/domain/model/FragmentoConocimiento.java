package com.lavadero.assistant.domain.model;

import java.util.UUID;

/**
 * Un pedazo de un {@link DocumentoConocimiento}. {@code embedding} es nulo mientras el servicio de
 * embeddings no lo haya calculado: el fragmento se encuentra igual por texto.
 */
public record FragmentoConocimiento(
    UUID id, UUID documentoId, int orden, String titulo, String texto, float[] embedding) {}
