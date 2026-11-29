package com.lavadero.identity.application.usecase;

import com.lavadero.identity.application.dto.ContactoClienteDto;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Celular y consentimiento actuales del cliente autenticado (entrada: su id de usuario). */
@Service
public class ObtenerContactoClienteUseCase implements UseCase<UUID, ContactoClienteDto> {

  private final UsuarioRepository usuarioRepository;

  public ObtenerContactoClienteUseCase(UsuarioRepository usuarioRepository) {
    this.usuarioRepository = usuarioRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public ContactoClienteDto execute(UUID usuarioId) {
    return usuarioRepository
        .findById(usuarioId)
        .map(ContactoClienteMapper::toDto)
        .orElseThrow(() -> NotFoundException.de("Usuario", usuarioId));
  }
}
