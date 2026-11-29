package com.lavadero.identity.interfaces.rest.dto;

import static com.lavadero.identity.interfaces.rest.dto.LimitesCampos.*;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * El formato del celular lo valida el dominio ({@code TelefonoCelular}); aquí solo se acota el
 * tamaño del texto crudo. Sin celular ({@code null} o vacío) el cliente no puede aceptar avisos.
 */
public record ActualizarContactoRequest(
    @Size(max = TELEFONO_MAX) String telefono, @NotNull Boolean aceptaWhatsapp) {}
