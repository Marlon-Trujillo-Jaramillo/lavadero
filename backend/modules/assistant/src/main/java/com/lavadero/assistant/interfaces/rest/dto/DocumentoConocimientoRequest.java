package com.lavadero.assistant.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code categoria}: POLITICA | PREGUNTA_FRECUENTE | CUIDADOS | OTRO. */
public record DocumentoConocimientoRequest(
    @NotBlank(message = "El título es obligatorio")
        @Size(max = 120, message = "El título admite hasta 120 caracteres")
        String titulo,
    @NotBlank(message = "La categoría es obligatoria") String categoria,
    @NotBlank(message = "El contenido es obligatorio")
        @Size(max = 8000, message = "El contenido admite hasta 8.000 caracteres")
        String contenido,
    Boolean activo) {}
