package com.lavadero.identity.application.usecase;

import com.lavadero.identity.application.command.ActualizarContactoClienteCommand;
import com.lavadero.identity.application.dto.ContactoClienteDto;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El cliente guarda su celular y decide si acepta avisos de su reserva por WhatsApp (spec 015). Las
 * reglas (formato del celular, aceptar exige celular, fecha del consentimiento) viven en {@link
 * Usuario#actualizarContacto}. Solo toca al propio usuario autenticado: el id sale del JWT, nunca
 * del cuerpo de la petición.
 */
@Service
public class ActualizarContactoClienteUseCase
    implements UseCase<ActualizarContactoClienteCommand, ContactoClienteDto> {

  private final UsuarioRepository usuarioRepository;
  private final Clock reloj;

  public ActualizarContactoClienteUseCase(UsuarioRepository usuarioRepository, Clock reloj) {
    this.usuarioRepository = usuarioRepository;
    this.reloj = reloj;
  }

  @Override
  @Transactional
  public ContactoClienteDto execute(ActualizarContactoClienteCommand input) {
    Usuario usuario =
        usuarioRepository
            .findById(input.usuarioId())
            .orElseThrow(() -> NotFoundException.de("Usuario", input.usuarioId()));
    usuario.actualizarContacto(input.telefono(), input.aceptaWhatsapp(), reloj.instant());
    usuarioRepository.save(usuario);
    return ContactoClienteMapper.toDto(usuario);
  }
}
