package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.shared.application.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NegocioFalsoTest {

  private static final UUID CLIENTE = UUID.randomUUID();

  @Test
  void exponeLosCatalogosYUnaSucursal() {
    NegocioFalso lavadero = new NegocioFalso("lavadero");
    NegocioFalso barberia = new NegocioFalso("barberia");

    assertThat(lavadero.servicios())
        .extracting(ServicioDto::nombre)
        .containsExactly(
            "Lavado de moto",
            "Lavado básico",
            "Lavado completo",
            "Lavado de camioneta",
            "Lavado premium");
    assertThat(lavadero.servicios().getFirst().duracionEstimadaMinutos()).isEqualTo(30);
    assertThat(lavadero.servicios().getLast().precio().intValue()).isEqualTo(80_000);
    assertThat(barberia.servicios())
        .extracting(ServicioDto::nombre)
        .containsExactly(
            "Diseño / líneas",
            "Perfilado de barba",
            "Corte niño",
            "Corte clásico",
            "Afeitado con toalla caliente",
            "Fade",
            "Corte + barba");
    assertThat(barberia.sucursales()).hasSize(1);
  }

  @Test
  void calculaHorariosSinLosOcupadosNiDomingosYSoloFuturosDeHoy() {
    NegocioFalso negocio = new NegocioFalso("lavadero");
    UUID servicio = negocio.servicios().getFirst().id();

    List<Instant> manana = negocio.horariosLibres(servicio, LocalDate.of(2026, 12, 10), null);
    List<Instant> hoy = negocio.horariosLibres(servicio, NegocioFalso.HOY, null);

    assertThat(manana).hasSize(18);
    assertThat(hora(manana.getFirst())).isEqualTo(LocalTime.of(8, 0));
    assertThat(hora(manana.getLast())).isEqualTo(LocalTime.of(17, 30));
    assertThat(manana.stream().map(NegocioFalsoTest::hora))
        .doesNotContain(LocalTime.of(11, 0), LocalTime.of(15, 0));
    assertThat(hora(hoy.getFirst())).isEqualTo(LocalTime.of(10, 30));
    assertThat(negocio.horariosLibres(servicio, LocalDate.of(2026, 12, 13), null)).isEmpty();
  }

  @Test
  void registraLaReservaExitosaConSusDatosComoEfectoMasFuerte() {
    NegocioFalso negocio = new NegocioFalso("lavadero");
    ServicioDto servicio = negocio.servicios().get(2);
    LocalDateTime fechaHora = LocalDateTime.of(2026, 12, 10, 10, 0);

    negocio.horariosLibres(servicio.id(), fechaHora.toLocalDate(), null);
    negocio.reservar(CLIENTE, servicio.id(), fechaHora, null);

    assertThat(negocio.efecto())
        .isEqualTo(new EfectoNegocio("reservar", "Lavado completo", "2026-12-10", "10:00", null));
  }

  @Test
  void cancelarRegistraElNumeroSegunElOrdenDeProximasReservas() {
    NegocioFalso negocio = new NegocioFalso("barberia");
    List<ReservaDto> reservas = negocio.proximasReservas(CLIENTE);

    assertThat(reservas).hasSize(2);
    assertThat(nombre(negocio, reservas.get(0))).isEqualTo("Fade");
    assertThat(hora(reservas.get(0).fechaHoraInicio())).isEqualTo(LocalTime.of(16, 0));

    negocio.cancelar(CLIENTE, reservas.get(1).id());

    assertThat(negocio.efecto()).isEqualTo(new EfectoNegocio("cancelar", null, null, null, 2));
  }

  @Test
  void noRegistraUnaReservaCuandoElHorarioNoEstaLibre() {
    NegocioFalso negocio = new NegocioFalso("lavadero");
    ServicioDto servicio = negocio.servicios().getFirst();

    assertThatThrownBy(
            () ->
                negocio.reservar(
                    CLIENTE, servicio.id(), LocalDateTime.of(2026, 12, 10, 11, 0), null))
        .isInstanceOf(ValidationException.class);
    assertThat(negocio.efecto().tipo()).isEqualTo("ninguno");
  }

  private static LocalTime hora(Instant instant) {
    return instant.atZone(NegocioFalso.ZONA).toLocalTime();
  }

  private static String nombre(NegocioFalso negocio, ReservaDto reserva) {
    return negocio.nombreServicio(reserva.servicioId());
  }
}
