package com.lavadero.assistant.domain.model;

import java.util.UUID;

/**
 * Un fragmento que encontró la búsqueda híbrida, con las señales de cada rama: su posición y rango
 * en la búsqueda por texto y su posición y similitud coseno en la búsqueda por vector (nulos si esa
 * rama no lo encontró). {@code puntaje} es la fusión por Reciprocal Rank Fusion.
 */
public record FragmentoRecuperado(
    UUID fragmentoId,
    UUID documentoId,
    String titulo,
    String texto,
    double puntaje,
    Integer posicionTexto,
    Double rangoTexto,
    Integer posicionVector,
    Double similitud) {}
