package com.lavadero.scheduling.domain.model.mantenimiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CalculadoraMantenimientoTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID VEHICULO = UUID.randomUUID();
  private static final LocalDate HOY = LocalDate.of(2026, 12, 16);

  private static PlanMantenimiento plan(Integer km, Integer dias) {
    return new PlanMantenimiento(TENANT, UUID.randomUUID(), km, dias);
  }

  private static LecturaKilometraje lectura(String fecha, int km) {
    return new LecturaKilometraje(
        UUID.randomUUID(), TENANT, VEHICULO, null, km, Instant.parse(fecha + "T15:00:00Z"));
  }

  @Test
  void alDiaCuandoFaltanMuchosKmYDias() {
    // Cambio de aceite cada 5.000 km o 180 días; se hizo el 1 dic a los 10.000 km.
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, 180),
            new ServicioRealizado(LocalDate.of(2026, 12, 1), 10_000),
            List.of(lectura("2026-12-01", 10_000), lectura("2026-12-11", 10_500)),
            HOY);

    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.AL_DIA);
    assertThat(e.kmActual()).isEqualTo(10_500);
    assertThat(e.kmPorDia()).isEqualTo(50.0);
    assertThat(e.vencimientoKm()).isEqualTo(15_000);
    assertThat(e.kmRestantes()).isEqualTo(4_500);
    // 4.500 km a 50 km/día = 90 días, antes que los 180 días del plan.
    assertThat(e.fechaEstimada()).isEqualTo(HOY.plusDays(90));
    assertThat(e.vencimientoFecha()).isEqualTo(LocalDate.of(2026, 12, 1).plusDays(180));
  }

  @Test
  void vencidoCuandoYaPasoElKilometraje() {
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, null),
            new ServicioRealizado(LocalDate.of(2026, 10, 1), 10_000),
            List.of(lectura("2026-10-01", 10_000), lectura("2026-12-15", 15_200)),
            HOY);

    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.VENCIDO);
    assertThat(e.kmRestantes()).isEqualTo(-200);
  }

  @Test
  void vencidoPorTiempoAunqueCasiNoSeUse() {
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, 180),
            new ServicioRealizado(LocalDate.of(2026, 5, 1), 10_000),
            List.of(lectura("2026-05-01", 10_000), lectura("2026-12-10", 10_800)),
            HOY);

    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.VENCIDO);
  }

  @Test
  void proximoCuandoElRitmoLoLlevaAlKilometrajeEnMenosDe15Dias() {
    // Un taxi: 300 km/día. Le faltan 3.000 km = 10 días.
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(10_000, null),
            new ServicioRealizado(LocalDate.of(2026, 11, 22), 50_000),
            List.of(lectura("2026-11-22", 50_000), lectura("2026-12-16", 57_000)),
            HOY);

    assertThat(e.kmPorDia()).isCloseTo(291.7, org.assertj.core.data.Offset.offset(0.1));
    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.PROXIMO);
    assertThat(e.fechaEstimada()).isEqualTo(HOY.plusDays(11));
  }

  @Test
  void proximoCuandoQuedaMenosDel10PorCientoDelIntervalo() {
    // Sin ritmo (una sola lectura): decide solo por km restantes.
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, null),
            new ServicioRealizado(LocalDate.of(2026, 9, 1), 10_000),
            List.of(lectura("2026-12-15", 14_600)),
            HOY);

    assertThat(e.kmPorDia()).isNull();
    assertThat(e.fechaEstimada()).isNull();
    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.PROXIMO);
  }

  @Test
  void sinKilometrajeDecideSoloPorTiempo() {
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, 30),
            new ServicioRealizado(LocalDate.of(2026, 12, 6), null),
            List.of(),
            HOY);

    assertThat(e.vencimientoKm()).isNull();
    assertThat(e.fechaEstimada()).isEqualTo(LocalDate.of(2027, 1, 5));
    assertThat(e.estado()).isEqualTo(EstadoMantenimiento.AL_DIA);
  }

  @Test
  void elPlanExigeAlMenosUnIntervaloYRangosRazonables() {
    assertThatThrownBy(() -> plan(null, null)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> plan(50, null)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> plan(null, 0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void elOdometroNoRetrocede() {
    assertThatThrownBy(
            () -> LecturaKilometraje.nueva(TENANT, VEHICULO, null, 9_000, Instant.now(), 10_000))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no puede ser menor");
    assertThat(LecturaKilometraje.nueva(TENANT, VEHICULO, null, 10_000, Instant.now(), 10_000))
        .isNotNull();
  }

  @Test
  void unPlanSoloPorKmSinLecturaNoSePuedeEvaluarYNoSaleAlDia() {
    var e =
        CalculadoraMantenimiento.evaluar(
            plan(5_000, null),
            new ServicioRealizado(LocalDate.of(2025, 1, 6), null),
            List.of(),
            HOY);

    assertThat(e.estado().name()).isEqualTo("SIN_DATOS");
  }

  @Test
  void unaLecturaCorregidaDebeCaberEntreLaAnteriorYLaSiguiente() {
    var anterior = lectura("2026-10-01", 10_000);
    var errada = lectura("2026-11-01", 11_900);
    var siguiente = lectura("2026-12-01", 12_000);
    var todas = List.of(siguiente, errada, anterior);

    var corregida = errada.corregida(11_000, todas);

    assertThat(corregida.kilometraje()).isEqualTo(11_000);
    assertThat(corregida.id()).isEqualTo(errada.id());
    assertThatThrownBy(() -> errada.corregida(9_999, todas))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> errada.corregida(12_001, todas))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
