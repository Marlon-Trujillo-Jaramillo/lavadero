package com.lavadero.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Validación del celular y reglas del consentimiento de WhatsApp (spec 015, fase 2). */
class UsuarioContactoTest {

  private static final Instant T0 = Instant.parse("2026-11-29T10:00:00Z");
  private static final Instant T1 = Instant.parse("2026-11-30T10:00:00Z");

  @Test
  void aceptaCelularColombianoDeDiezDigitosQueEmpiezaPorTres() {
    assertThat(TelefonoCelular.de("3001234567").valor()).isEqualTo("3001234567");
    assertThat(TelefonoCelular.de(" 300 123-4567 ").valor()).isEqualTo("3001234567");
    assertThat(TelefonoCelular.de("(300) 123 4567").valor()).isEqualTo("3001234567");
  }

  @Test
  void aceptaCelularInternacionalConMas() {
    assertThat(TelefonoCelular.de("+57 300 123 4567").valor()).isEqualTo("+573001234567");
    assertThat(TelefonoCelular.de("+34612345678").valor()).isEqualTo("+34612345678");
  }

  @Test
  void rechazaLosFormatosInvalidos() {
    List<String> invalidos =
        List.of(
            "",
            "abc",
            "300123456",
            "30012345678",
            "2001234567",
            "573001234567",
            "+3001234567",
            "+5730012345678901",
            "300-abc-4567");
    for (String invalido : invalidos) {
      assertThatThrownBy(() -> TelefonoCelular.de(invalido))
          .as("celular %s", invalido)
          .isInstanceOf(IllegalArgumentException.class);
    }
    assertThatThrownBy(() -> TelefonoCelular.de(null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void aceptarGuardaElCelularNormalizadoYLaFecha() {
    Usuario cliente = cliente();

    cliente.actualizarContacto("300 123 4567", true, T0);

    assertThat(cliente.getTelefono()).map(TelefonoCelular::valor).contains("3001234567");
    assertThat(cliente.isAceptaWhatsapp()).isTrue();
    assertThat(cliente.getAceptaWhatsappEn()).contains(T0);
  }

  @Test
  void aceptarSinCelularEsInvalido() {
    Usuario cliente = cliente();

    assertThatThrownBy(() -> cliente.actualizarContacto(null, true, T0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> cliente.actualizarContacto("   ", true, T0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(cliente.isAceptaWhatsapp()).isFalse();
  }

  @Test
  void unCelularInvalidoNoCambiaNada() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", true, T0);

    assertThatThrownBy(() -> cliente.actualizarContacto("123", true, T1))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(cliente.getTelefono()).map(TelefonoCelular::valor).contains("3001234567");
    assertThat(cliente.getAceptaWhatsappEn()).contains(T0);
  }

  @Test
  void retirarElConsentimientoLimpiaLaFechaYConservaElCelular() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", true, T0);

    cliente.actualizarContacto("3001234567", false, T1);

    assertThat(cliente.isAceptaWhatsapp()).isFalse();
    assertThat(cliente.getAceptaWhatsappEn()).isEmpty();
    assertThat(cliente.getTelefono()).map(TelefonoCelular::valor).contains("3001234567");
  }

  @Test
  void guardarDeNuevoConLoMismoConservaLaFechaOriginal() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", true, T0);

    cliente.actualizarContacto("300 123 4567", true, T1);

    assertThat(cliente.getAceptaWhatsappEn()).contains(T0);
  }

  @Test
  void cambiarDeNumeroEstandoAceptadoSellaUnaFechaNueva() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", true, T0);

    cliente.actualizarContacto("3109876543", true, T1);

    assertThat(cliente.getAceptaWhatsappEn()).contains(T1);
  }

  @Test
  void aceptarDeNuevoTrasRetirarSellaUnaFechaNueva() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", true, T0);
    cliente.actualizarContacto("3001234567", false, T0);

    cliente.actualizarContacto("3001234567", true, T1);

    assertThat(cliente.getAceptaWhatsappEn()).contains(T1);
  }

  @Test
  void sinConsentimientoSePuedeBorrarElCelular() {
    Usuario cliente = cliente();
    cliente.actualizarContacto("3001234567", false, T0);

    cliente.actualizarContacto("", false, T1);

    assertThat(cliente.getTelefono()).isEmpty();
    assertThat(cliente.getAceptaWhatsappEn()).isEmpty();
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
