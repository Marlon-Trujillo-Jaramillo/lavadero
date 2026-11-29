package com.lavadero.identity.interfaces.rest.dto;

import com.lavadero.identity.application.dto.ContactoClienteDto;
import java.time.Instant;

public record ContactoClienteResponse(
    String telefono, boolean aceptaWhatsapp, Instant aceptaWhatsappEn) {

  public static ContactoClienteResponse from(ContactoClienteDto dto) {
    return new ContactoClienteResponse(
        dto.telefono(), dto.aceptaWhatsapp(), dto.aceptaWhatsappEn());
  }
}
