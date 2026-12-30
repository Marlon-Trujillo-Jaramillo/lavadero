package com.lavadero.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

class ActividadRecienteTest {

  private static final Instant INICIO = Instant.parse("2026-12-29T15:00:00Z");
  private static final Duration CINCO_MIN = Duration.ofMinutes(5);

  private final Clock reloj = mock(Clock.class);

  private ActividadReciente actividad(Duration reposoTras) {
    when(reloj.instant()).thenReturn(INICIO);
    return new ActividadReciente(reloj, reposoTras);
  }

  private void pasan(Duration tiempo) {
    when(reloj.instant()).thenReturn(INICIO.plus(tiempo));
  }

  @Test
  void reposaCuandoPasaElTiempoSinPeticionesYUnaPeticionLoDespierta() {
    ActividadReciente actividad = actividad(CINCO_MIN);
    pasan(CINCO_MIN);
    assertThat(actividad.enReposo()).isFalse();
    pasan(CINCO_MIN.plusSeconds(1));
    assertThat(actividad.enReposo()).isTrue();

    actividad.registrar();

    assertThat(actividad.enReposo()).isFalse();
  }

  @Test
  void enCeroNuncaReposa() {
    ActividadReciente actividad = actividad(Duration.ZERO);
    pasan(Duration.ofDays(30));
    assertThat(actividad.enReposo()).isFalse();
  }

  @Test
  void enReposoElRelayNoTocaLaBase() {
    ActividadReciente actividad = actividad(CINCO_MIN);
    pasan(Duration.ofHours(1));
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    PlatformTransactionManager transacciones = mock(PlatformTransactionManager.class);

    new RelayOutbox(jdbc, transacciones, mock(TransporteEventos.class), reloj, actividad)
        .programado();

    verifyNoInteractions(jdbc, transacciones);
  }
}
