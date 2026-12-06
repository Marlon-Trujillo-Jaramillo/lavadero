package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.application.port.Intencion;
import com.lavadero.assistant.application.port.Intencion.Accion;
import com.lavadero.assistant.application.usecase.ValidadorIntencion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidadorIntencionTest {

  private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
  // Miércoles 9 dic 2026, 10:00 en Colombia.
  private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), BOGOTA);
  private static final LocalDate HOY = LocalDate.of(2026, 12, 9);
  private static final List<String> SERVICIOS = List.of("Lavado básico", "Lavado premium");

  private final ValidadorIntencion validador = new ValidadorIntencion(RELOJ);

  private List<String> validar(Intencion intencion) {
    return validador.validar(intencion, SERVICIOS, () -> 2);
  }

  private static Intencion reservar(String servicio, LocalDate fecha, LocalTime hora) {
    return new Intencion(Accion.RESERVAR, servicio, fecha, hora, null);
  }

  @Test
  void unaReservaCompletaYBienFormadaNoTieneErrores() {
    assertThat(validar(reservar("Lavado básico", HOY.plusDays(1), LocalTime.of(15, 0)))).isEmpty();
  }

  @Test
  void reservarExigeServicioFechaYHora() {
    assertThat(validar(Intencion.de(Accion.RESERVAR)))
        .hasSize(3)
        .anyMatch(e -> e.contains("servicio"))
        .anyMatch(e -> e.contains("fecha"))
        .anyMatch(e -> e.contains("hora"));
  }

  @Test
  void elServicioDebeSerUnNombreDelCatalogo() {
    assertThat(validar(reservar("Lavado inventado", HOY.plusDays(1), LocalTime.of(9, 0))))
        .singleElement()
        .asString()
        .contains("Lavado inventado")
        .contains("Lavado básico");
  }

  @Test
  void laFechaNoPuedeSerPasada() {
    assertThat(validar(reservar("Lavado básico", HOY.minusDays(1), LocalTime.of(9, 0))))
        .singleElement()
        .asString()
        .contains("2026-12-08");
  }

  @Test
  void hoyEsUnaFechaValida() {
    assertThat(validar(reservar("Lavado básico", HOY, LocalTime.of(11, 0)))).isEmpty();
  }

  @Test
  void laFechaAceptaHastaSesentaDiasYNoMas() {
    assertThat(validar(reservar("Lavado básico", HOY.plusDays(60), LocalTime.of(9, 0)))).isEmpty();
    assertThat(validar(reservar("Lavado básico", HOY.plusDays(61), LocalTime.of(9, 0))))
        .singleElement()
        .asString()
        .contains("60 días");
  }

  @Test
  void laHoraDebeEstarEntreLas5YLas22() {
    LocalDate dia = HOY.plusDays(1);
    assertThat(validar(reservar("Lavado básico", dia, LocalTime.of(4, 59)))).hasSize(1);
    assertThat(validar(reservar("Lavado básico", dia, LocalTime.of(5, 0)))).isEmpty();
    assertThat(validar(reservar("Lavado básico", dia, LocalTime.of(22, 0)))).isEmpty();
    assertThat(validar(reservar("Lavado básico", dia, LocalTime.of(22, 1)))).hasSize(1);
  }

  @Test
  void siLaFechaEsHoyLaHoraNoPuedeHaberPasado() {
    assertThat(validar(reservar("Lavado básico", HOY, LocalTime.of(9, 0))))
        .singleElement()
        .asString()
        .contains("ya pasó");
    assertThat(validar(reservar("Lavado básico", HOY, LocalTime.of(10, 0)))).hasSize(1);
  }

  @Test
  void cancelarConNumeroExigeQueExistaEntreLasProximasReservas() {
    assertThat(validar(new Intencion(Accion.CANCELAR, null, null, null, 2))).isEmpty();
    assertThat(validar(new Intencion(Accion.CANCELAR, null, null, null, 3)))
        .singleElement()
        .asString()
        .contains("3")
        .contains("2");
    assertThat(validar(new Intencion(Accion.CANCELAR, null, null, null, 0))).hasSize(1);
  }

  @Test
  void cancelarSinNumeroEsValidoYNoConsultaLasReservas() {
    List<String> errores =
        validador.validar(
            Intencion.de(Accion.CANCELAR),
            SERVICIOS,
            () -> {
              throw new AssertionError("no debía consultar las reservas");
            });

    assertThat(errores).isEmpty();
  }

  @Test
  void sinAccionHayError() {
    assertThat(validar(new Intencion(null, null, null, null, null))).hasSize(1);
  }
}
