package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CuotaIaEnMemoriaTest {

  private static final UUID LAVADERO = UUID.randomUUID();
  private static final UUID ANA = UUID.randomUUID();
  private static final UUID BETO = UUID.randomUUID();

  private final AtomicLong millis =
      new AtomicLong(Instant.parse("2026-12-02T15:00:00Z").toEpochMilli());
  private final Clock reloj =
      new Clock() {
        @Override
        public ZoneOffset getZone() {
          return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
          return this;
        }

        @Override
        public Instant instant() {
          return Instant.ofEpochMilli(millis.get());
        }
      };
  private final CuotaIaEnMemoria cuota =
      new CuotaIaEnMemoria(new AsistenteIaProperties(null, null, null, 0, 20, 5), reloj);

  @Test
  void unSoloClienteNoAgotaElCupoDelLavadero() {
    for (int i = 0; i < 5; i++) {
      assertThat(cuota.consumir(LAVADERO, ANA)).isTrue();
    }

    assertThat(cuota.consumir(LAVADERO, ANA)).isFalse();
    assertThat(cuota.consumir(LAVADERO, BETO)).isTrue();
  }

  @Test
  void elCupoDelLavaderoSigueLimitandoATodosJuntos() {
    for (int i = 0; i < 20; i++) {
      assertThat(cuota.consumir(LAVADERO, UUID.randomUUID())).isTrue();
    }

    assertThat(cuota.consumir(LAVADERO, BETO)).isFalse();
  }

  @Test
  void alPasarElMinutoSeRenuevaYLasVentanasViejasSeBorran() {
    for (int i = 0; i < 6; i++) {
      cuota.consumir(LAVADERO, ANA);
    }
    millis.addAndGet(60_000);

    assertThat(cuota.consumir(LAVADERO, BETO)).isTrue();
    assertThat(cuota.ventanasActivas()).isEqualTo(2);
    assertThat(cuota.consumir(LAVADERO, ANA)).isTrue();
  }
}
