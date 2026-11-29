package com.lavadero.identity.application.dto;

import java.time.Instant;

/** Celular normalizado del cliente y su consentimiento para avisos por WhatsApp. */
public record ContactoClienteDto(
    String telefono, boolean aceptaWhatsapp, Instant aceptaWhatsappEn) {}
