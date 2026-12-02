package com.lavadero.tenant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TenantTest {

  private static final UUID PLAN = UUID.randomUUID();

  @Test
  void unNegocioNuevoSinVerticalEsLavadero() {
    assertThat(Tenant.nuevo("Lavadero", "900-1", "lavadero-uno", PLAN).getVertical())
        .isEqualTo(Vertical.LAVADERO);
  }

  @Test
  void unNegocioNuevoGuardaSuVertical() {
    assertThat(
            Tenant.nuevo("Barbería", "900-2", "barberia-uno", PLAN, Vertical.BARBERIA)
                .getVertical())
        .isEqualTo(Vertical.BARBERIA);
  }

  @Test
  void laVerticalEsObligatoria() {
    assertThatThrownBy(
            () ->
                new Tenant(
                    UUID.randomUUID(),
                    "Barbería",
                    "900-3",
                    "barberia-dos",
                    TenantEstado.ACTIVO,
                    PLAN,
                    Instant.now(),
                    null))
        .isInstanceOf(NullPointerException.class);
  }
}
