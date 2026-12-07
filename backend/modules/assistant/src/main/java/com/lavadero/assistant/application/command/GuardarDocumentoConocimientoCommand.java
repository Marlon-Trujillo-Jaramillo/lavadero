package com.lavadero.assistant.application.command;

import java.util.UUID;

/** Crear ({@code id} nulo) o editar un documento de la base de conocimiento. */
public record GuardarDocumentoConocimientoCommand(
    UUID id, String titulo, String categoria, String contenido, boolean activo) {}
