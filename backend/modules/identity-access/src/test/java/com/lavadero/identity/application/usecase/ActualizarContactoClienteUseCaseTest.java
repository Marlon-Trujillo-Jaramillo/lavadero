package com.lavadero.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.identity.application.command.ActualizarContactoClienteCommand;
import com.lavadero.identity.application.dto.ContactoClienteDto;
import com.lavadero.identity.domain.model.Rol;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.model.UsuarioEstado;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActualizarContactoClienteUseCaseTest {

  private static final Instant AHORA = Instant.parse("2026-11-29T15:00:00Z");

  private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
  private final ActualizarContactoClienteUseCase useCase =
      new ActualizarContactoClienteUseCase(usuarios, Clock.fixed(AHORA, ZoneOffset.UTC));

  @Test
  void guardaElCelularNormalizadoYSellaElConsentimientoConLaHoraDelReloj() {
    Usuario ana = cliente();
    when(usuarios.findById(ana.getId())).thenReturn(Optional.of(ana));

    ContactoClienteDto resultado =
        useCase.execute(new ActualizarContactoClienteCommand(ana.getId(), "300 123 4567", true));

    assertThat(resultado).isEqualTo(new ContactoClienteDto("3001234567", true, AHORA));
    verify(usuarios).save(ana);
  }

  @Test
  void retirarElConsentimientoLimpiaLaFecha() {
    Usuario ana = cliente();
    ana.actualizarContacto("3001234567", true, AHORA.minusSeconds(60));
    when(usuarios.findById(ana.getId())).thenReturn(Optional.of(ana));

    ContactoClienteDto resultado =
        useCase.execute(new ActualizarContactoClienteCommand(ana.getId(), "3001234567", false));

    assertThat(resultado).isEqualTo(new ContactoClienteDto("3001234567", false, null));
  }

  @Test
  void unCelularInvalidoNoSeGuarda() {
    Usuario ana = cliente();
    when(usuarios.findById(ana.getId())).thenReturn(Optional.of(ana));

    assertThatThrownBy(
            () ->
                useCase.execute(new ActualizarContactoClienteCommand(ana.getId(), "12345", true)))
        .isInstanceOf(IllegalArgumentException.class);

    verify(usuarios, never()).save(any());
  }

  @Test
  void unUsuarioQueNoEsDelTenantActualEsNotFound() {
    UUID ajeno = UUID.randomUUID();
    when(usuarios.findById(ajeno)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> useCase.execute(new ActualizarContactoClienteCommand(ajeno, "3001234567", true)))
        .isInstanceOf(NotFoundException.class);
  }

  private static Usuario cliente() {
    return new Usuario(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "ana@correo.com",
        "Ana",
        "hash",
        EnumSet.of(Rol.CLIENTE),
        false,
        UsuarioEstado.ACTIVO,
        null);
  }
}
