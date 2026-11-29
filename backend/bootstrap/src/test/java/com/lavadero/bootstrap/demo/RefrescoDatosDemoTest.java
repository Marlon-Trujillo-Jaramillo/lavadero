package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RefrescoDatosDemoTest {

  private static final Duration SEIS_HORAS = Duration.ofHours(6);
  // 2026-12-02 10:00 en Bogota.
  private static final Instant AHORA = Instant.parse("2026-12-02T15:00:00Z");

  @Test
  void sinMarcaSiempreRegenera() {
    assertThat(RefrescoDatosDemo.desactualizado(null, AHORA, SEIS_HORAS)).isTrue();
  }

  @Test
  void datosRecientesDelMismoDiaNoSeRegeneran() {
    assertThat(
            RefrescoDatosDemo.desactualizado(AHORA.minus(Duration.ofHours(2)), AHORA, SEIS_HORAS))
        .isFalse();
  }

  @Test
  void datosConMasDeLaEdadMaximaSeRegeneran() {
    assertThat(
            RefrescoDatosDemo.desactualizado(AHORA.minus(Duration.ofHours(7)), AHORA, SEIS_HORAS))
        .isTrue();
  }

  @Test
  void datosDeAyerEnBogotaSeRegeneranAunqueSeanRecientes() {
    // 23:50 de Bogota del dia anterior, 10 horas... pero solo 10 min antes de medianoche local.
    Instant ahora = Instant.parse("2026-12-02T05:05:00Z"); // 00:05 Bogota
    Instant marca = Instant.parse("2026-12-02T04:55:00Z"); // 23:55 Bogota del dia anterior
    assertThat(RefrescoDatosDemo.desactualizado(marca, ahora, SEIS_HORAS)).isTrue();
  }
}
