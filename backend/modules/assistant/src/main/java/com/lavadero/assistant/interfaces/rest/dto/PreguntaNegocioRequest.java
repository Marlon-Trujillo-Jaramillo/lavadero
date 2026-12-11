package com.lavadero.assistant.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PreguntaNegocioRequest(
    @NotBlank(message = "Escribe una pregunta")
        @Size(max = 300, message = "La pregunta admite hasta 300 caracteres")
        String pregunta) {}
