package com.lavadero.scheduling.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Empleado asignado y comisión congelada al completar (spec 022). */
class ReservaEmpleadoTest {

  private static final UUID BARBERO = UUID.randomUUID();

  private Reserva nueva(String precio) {
    return Reserva.nueva(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        Instant.now(),
        30,
        Money.cop(new BigDecimal(precio)));
  }

  @Test
  void nueva_reserva_no_tiene_empleado_ni_comision() {
    Reserva reserva = nueva("25000");
    assertThat(reserva.getEmpleadoId()).isEmpty();
    assertThat(reserva.getComision()).isEmpty();
    assertThat(reserva.getComisionMonto()).isEmpty();
  }

  @Test
  void se_asigna_y_se_quita_el_empleado_mientras_esta_activa() {
    Reserva reserva = nueva("25000");
    reserva.asignarEmpleado(BARBERO);
    assertThat(reserva.getEmpleadoId()).contains(BARBERO);
    reserva.iniciar();
    reserva.asignarEmpleado(null);
    assertThat(reserva.getEmpleadoId()).isEmpty();
  }

  @Test
  void no_se_reasigna_una_reserva_completada_o_cancelada() {
    Reserva completada = nueva("25000");
    completada.iniciar();
    completada.completar(null);
    assertThatThrownBy(() -> completada.asignarEmpleado(BARBERO))
        .isInstanceOf(IllegalStateException.class);

    Reserva cancelada = nueva("25000");
    cancelada.cancelar();
    assertThatThrownBy(() -> cancelada.asignarEmpleado(BARBERO))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void iniciar_sin_empleado_asigna_a_quien_inicia() {
    Reserva reserva = nueva("25000");
    reserva.iniciar(BARBERO);
    assertThat(reserva.getEmpleadoId()).contains(BARBERO);
  }

  @Test
  void iniciar_no_pisa_el_empleado_ya_asignado() {
    Reserva reserva = nueva("25000");
    reserva.asignarEmpleado(BARBERO);
    reserva.iniciar(UUID.randomUUID());
    assertThat(reserva.getEmpleadoId()).contains(BARBERO);
  }

  @Test
  void completar_congela_el_porcentaje_y_calcula_la_comision_redondeada_al_peso() {
    Reserva reserva = nueva("27500");
    reserva.asignarEmpleado(BARBERO);
    reserva.iniciar();
    reserva.completar(PorcentajeComision.de(new BigDecimal("45.5")));
    assertThat(reserva.getComision()).contains(PorcentajeComision.de(new BigDecimal("45.50")));
    // 27500 × 45.5 % = 12512.5 → 12513 (HALF_UP)
    assertThat(reserva.getComisionMonto()).contains(Money.cop(new BigDecimal("12513")));
  }

  @Test
  void completar_sin_empleado_no_congela_comision() {
    Reserva reserva = nueva("25000");
    reserva.iniciar();
    reserva.completar(PorcentajeComision.de(new BigDecimal("50")));
    assertThat(reserva.getComision()).isEmpty();
    assertThat(reserva.getComisionMonto()).isEmpty();
  }

  @Test
  void completar_con_empleado_sin_porcentaje_conocido_congela_cero() {
    Reserva reserva = nueva("25000");
    reserva.asignarEmpleado(BARBERO);
    reserva.iniciar();
    reserva.completar(null);
    assertThat(reserva.getComision()).contains(PorcentajeComision.CERO);
    assertThat(reserva.getComisionMonto()).contains(Money.cop(BigDecimal.ZERO));
  }

  @Test
  void porcentaje_fuera_de_0_a_100_se_rechaza() {
    assertThatThrownBy(() -> PorcentajeComision.de(new BigDecimal("-1")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> PorcentajeComision.de(new BigDecimal("100.01")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(PorcentajeComision.de(new BigDecimal("100")).valor()).isEqualByComparingTo("100");
  }
}
