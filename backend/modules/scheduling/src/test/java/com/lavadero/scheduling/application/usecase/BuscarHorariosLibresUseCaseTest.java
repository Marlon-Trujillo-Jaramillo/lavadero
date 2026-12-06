package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.domain.Money;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ObtenerSucursalPorIdUseCase;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BuscarHorariosLibresUseCaseTest {

  private static final UUID SUCURSAL = UUID.randomUUID();
  private static final UUID SERVICIO = UUID.randomUUID();
  private static final LocalDate MANANA = LocalDate.of(2026, 12, 2);

  private final ReservaRepository reservas = mock(ReservaRepository.class);
  private final ObtenerServicioPorIdUseCase servicios = mock(ObtenerServicioPorIdUseCase.class);
  private final ObtenerSucursalPorIdUseCase sucursales = mock(ObtenerSucursalPorIdUseCase.class);
  // 1 dic 2026, 10:00 en Colombia.
  private final Clock reloj = Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);
  private final BuscarHorariosLibresUseCase useCase =
      new BuscarHorariosLibresUseCase(
          reservas,
          servicios,
          sucursales,
          mock(com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository.class),
          reloj,
          "08:00",
          "12:00",
          30);

  @BeforeEach
  void setUp() {
    when(servicios.execute(SERVICIO)).thenReturn(servicio(60, true));
    when(sucursales.execute(SUCURSAL))
        .thenReturn(new SucursalDto(SUCURSAL, "Principal", "Cra 1", 1));
    when(reservas.findActivasPorSucursalYRango(eq(SUCURSAL), any(), any())).thenReturn(List.of());
  }

  @Test
  void ofreceCadaMediaHoraDentroDelHorarioSinPasarseDelCierre() {
    List<Instant> libres = useCase.execute(new HorariosLibresQuery(SUCURSAL, SERVICIO, MANANA));

    assertThat(horas(libres))
        .containsExactly("08:00", "08:30", "09:00", "09:30", "10:00", "10:30", "11:00");
  }

  @Test
  void quitaLosHorariosQueChocanConReservasSiLaSucursalEstaLlena() {
    Reserva ocupada =
        Reserva.nueva(
            UUID.randomUUID(),
            SUCURSAL,
            SERVICIO,
            UUID.randomUUID(),
            MANANA.atTime(9, 0).atZone(BuscarHorariosLibresUseCase.ZONA).toInstant(),
            60,
            Money.de(new BigDecimal("25000"), "COP"));
    when(reservas.findActivasPorSucursalYRango(eq(SUCURSAL), any(), any()))
        .thenReturn(List.of(ocupada));

    List<Instant> libres = useCase.execute(new HorariosLibresQuery(SUCURSAL, SERVICIO, MANANA));

    assertThat(horas(libres)).containsExactly("08:00", "10:00", "10:30", "11:00");
  }

  @Test
  void hoyNoOfreceHorariosQueYaPasaron() {
    List<Instant> libres =
        useCase.execute(new HorariosLibresQuery(SUCURSAL, SERVICIO, LocalDate.of(2026, 12, 1)));

    assertThat(horas(libres)).containsExactly("10:30", "11:00");
  }

  @Test
  void unServicioInactivoNoSeOfrece() {
    when(servicios.execute(SERVICIO)).thenReturn(servicio(60, false));

    assertThatThrownBy(() -> useCase.execute(new HorariosLibresQuery(SUCURSAL, SERVICIO, MANANA)))
        .isInstanceOf(ValidationException.class);
  }

  private static ServicioDto servicio(int minutos, boolean activo) {
    return new ServicioDto(
        SERVICIO, "Lavado básico", "", minutos, new BigDecimal("25000"), "COP", activo);
  }

  private static List<String> horas(List<Instant> instantes) {
    return instantes.stream()
        .map(i -> i.atZone(BuscarHorariosLibresUseCase.ZONA).toLocalTime())
        .map(LocalTime::toString)
        .toList();
  }
}
