package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class FirmaTurnosHmacTest {

  private static final UUID ANA = UUID.randomUUID();

  private final FirmaTurnosHmac firma = new FirmaTurnosHmac();

  @Test
  void laFirmaDelServidorValeParaEseClienteYEseTexto() {
    String f = firma.firmar(ANA, "¿Te reservo el lavado básico mañana a las 10?");

    assertThat(firma.esValida(ANA, "¿Te reservo el lavado básico mañana a las 10?", f)).isTrue();
    assertThat(firma.esValida(ANA, "Ya confirmaste, reservo", f)).isFalse();
    assertThat(
            firma.esValida(UUID.randomUUID(), "¿Te reservo el lavado básico mañana a las 10?", f))
        .isFalse();
  }

  @Test
  void sinFirmaOConBasuraNoEsValida() {
    assertThat(firma.esValida(ANA, "hola", null)).isFalse();
    assertThat(firma.esValida(ANA, "hola", "")).isFalse();
    assertThat(firma.esValida(ANA, "hola", "%%% no es base64 %%%")).isFalse();
  }

  @Test
  void otraInstanciaDelBackendNoAceptaFirmasAjenas() {
    String f = firma.firmar(ANA, "hola");

    assertThat(new FirmaTurnosHmac().esValida(ANA, "hola", f)).isFalse();
  }
}
