package com.lavadero.assistant.application.port;

import java.util.List;
import java.util.Map;

/**
 * Una acción que el modelo puede pedir. {@code parametros} = nombre → descripción (todos son texto;
 * el modelo los rellena y {@code HerramientasLavadero} los valida).
 */
public record Herramienta(
    String nombre, String descripcion, Map<String, String> parametros, List<String> requeridos) {}
