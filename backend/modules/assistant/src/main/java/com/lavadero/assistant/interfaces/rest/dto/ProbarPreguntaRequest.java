package com.lavadero.assistant.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProbarPreguntaRequest(
    @NotBlank(message = "Escribe una pregunta")
        @Size(max = 500, message = "La pregunta admite hasta 500 caracteres")
        String pregunta) {}
