package com.lavadero.identity.application.usecase;

import com.lavadero.identity.application.dto.ContactoClienteDto;
import com.lavadero.identity.domain.model.TelefonoCelular;
import com.lavadero.identity.domain.model.Usuario;
import java.time.Instant;

/** Mapeo compartido dominio→DTO entre los casos de uso de contacto del cliente. */
final class ContactoClienteMapper {

  private ContactoClienteMapper() {}

  static ContactoClienteDto toDto(Usuario usuario) {
    return new ContactoClienteDto(
        usuario.getTelefono().map(TelefonoCelular::valor).orElse(null),
        usuario.isAceptaWhatsapp(),
        usuario.getAceptaWhatsappEn().orElse(null));
  }
}
