package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.scheduling.application.command.AsignarEmpleadoCommand;
import com.lavadero.scheduling.application.command.ComisionesQuery;
import com.lavadero.scheduling.application.command.CrearReservaCommand;
import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ComisionesDto;
import com.lavadero.scheduling.domain.model.ComisionAgregada;
import com.lavadero.scheduling.domain.model.EmpleadoDeAgenda;
import com.lavadero.scheduling.domain.model.PorcentajeComision;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.PromocionRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.scheduling.domain.repository.VehiculoRepository;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.domain.Money;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ObtenerSucursalPorIdUseCase;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/** Reglas de la spec 022 en los casos de uso: crear, reasignar, iniciar, completar y reportar. */
class EmpleadoReservaUseCasesTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID SUCURSAL = UUID.randomUUID();
  private static final UUID OTRA_SUCURSAL = UUID.randomUUID();
  private static final UUID SERVICIO = UUID.randomUUID();
  private static final UUID CLIENTE = UUID.randomUUID();
  private static final UUID BARBERO = UUID.randomUUID();
  private static final Instant INICIO = Instant.parse("2026-12-10T15:00:00Z");

  private final ReservaRepository reservas = mock(ReservaRepository.class);
  private final EmpleadoAgendaRepository empleados = mock(EmpleadoAgendaRepository.class);
  private final AlcanceSucursal todo = AlcanceSucursal.todoElTenant();

  @BeforeEach
  void setUp() {
    TenantContext.set(TENANT);
    when(reservas.save(any())).thenAnswer(i -> i.getArgument(0));
    when(empleados.nombres(any())).thenReturn(Map.of(BARBERO, "Andrés"));
  }

  @AfterEach
  void tearDown() {
    TenantContext.clear();
  }

  private CrearReservaUseCase crear() {
    var servicios = mock(ObtenerServicioPorIdUseCase.class);
    var sucursales = mock(ObtenerSucursalPorIdUseCase.class);
    when(servicios.execute(any()))
        .thenReturn(
            new ServicioDto(SERVICIO, "Fade", null, 40, new BigDecimal("30000"), "COP", true));
    when(sucursales.execute(any())).thenReturn(new SucursalDto(SUCURSAL, "Principal", null, 3));
    var promociones = mock(PromocionRepository.class);
    return new CrearReservaUseCase(
        reservas,
        servicios,
        sucursales,
        mock(VehiculoRepository.class),
        promociones,
        new ResolvedorPromociones(promociones),
        empleados);
  }

  private CrearReservaCommand reservarCon(UUID empleado) {
    return new CrearReservaCommand(CLIENTE, SUCURSAL, SERVICIO, INICIO, null, null, empleado);
  }

  private void barberoActivoEn(UUID sucursal) {
    when(empleados.buscarActivo(BARBERO))
        .thenReturn(
            Optional.of(
                new EmpleadoDeAgenda(
                    BARBERO, "Andrés", sucursal, PorcentajeComision.de(new BigDecimal("50")))));
  }

  private Reserva reservaDelBarbero(Instant inicio) {
    Reserva r =
        Reserva.nueva(TENANT, SUCURSAL, SERVICIO, CLIENTE, inicio, 40, Money.cop(BigDecimal.TEN));
    r.asignarEmpleado(BARBERO);
    return r;
  }

  @Test
  void crear_con_empleado_libre_lo_asigna_y_devuelve_su_nombre() {
    barberoActivoEn(SUCURSAL);
    when(reservas.findActivasPorSucursalYRango(any(), any(), any())).thenReturn(List.of());

    var creada = crear().execute(reservarCon(BARBERO));

    assertThat(creada.empleadoId()).isEqualTo(BARBERO);
    assertThat(creada.empleadoNombre()).isEqualTo("Andrés");
  }

  @Test
  void crear_con_empleado_ocupado_se_rechaza() {
    barberoActivoEn(SUCURSAL);
    when(reservas.findActivasPorSucursalYRango(any(), any(), any()))
        .thenReturn(List.of(reservaDelBarbero(INICIO.minusSeconds(600))));

    assertThatThrownBy(() -> crear().execute(reservarCon(BARBERO)))
        .isInstanceOf(ValidationException.class)
        .hasMessage(EmpleadosDeReserva.MENSAJE_OCUPADO);
    verify(reservas, never()).save(any());
  }

  @Test
  void crear_con_empleado_de_otra_sucursal_responde_404() {
    barberoActivoEn(OTRA_SUCURSAL);
    when(reservas.findActivasPorSucursalYRango(any(), any(), any())).thenReturn(List.of());

    assertThatThrownBy(() -> crear().execute(reservarCon(BARBERO)))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void crear_con_cualquiera_no_asigna_a_nadie() {
    when(reservas.findActivasPorSucursalYRango(any(), any(), any())).thenReturn(List.of());

    assertThat(crear().execute(reservarCon(null)).empleadoId()).isNull();
  }

  @Test
  void reasignar_valida_agenda_sin_contar_la_propia_reserva() {
    barberoActivoEn(SUCURSAL);
    Reserva propia = reservaDelBarbero(INICIO);
    when(reservas.findById(propia.getId())).thenReturn(Optional.of(propia));
    when(reservas.findActivasPorSucursalYRango(any(), any(), any())).thenReturn(List.of(propia));

    var dto =
        new AsignarEmpleadoReservaUseCase(reservas, empleados)
            .execute(new AsignarEmpleadoCommand(propia.getId(), BARBERO, todo));

    assertThat(dto.empleadoId()).isEqualTo(BARBERO);
  }

  @Test
  void reasignar_una_completada_se_rechaza() {
    Reserva completada = reservaDelBarbero(INICIO);
    completada.iniciar();
    completada.completar(null);
    when(reservas.findById(completada.getId())).thenReturn(Optional.of(completada));

    assertThatThrownBy(
            () ->
                new AsignarEmpleadoReservaUseCase(reservas, empleados)
                    .execute(new AsignarEmpleadoCommand(completada.getId(), null, todo)))
        .isInstanceOf(ValidationException.class);
  }

  @Test
  void iniciar_sin_asignar_se_la_queda_el_empleado_que_inicia() {
    Reserva sinAsignar =
        Reserva.nueva(TENANT, SUCURSAL, SERVICIO, CLIENTE, INICIO, 40, Money.cop(BigDecimal.TEN));
    when(reservas.findById(sinAsignar.getId())).thenReturn(Optional.of(sinAsignar));

    var dto =
        new IniciarReservaUseCase(reservas)
            .execute(new ReservaStaffCommand(sinAsignar.getId(), todo, BARBERO));

    assertThat(dto.empleadoId()).isEqualTo(BARBERO);
  }

  @Test
  void iniciar_sin_asignar_con_el_empleado_ocupado_inicia_pero_queda_sin_asignar() {
    Reserva sinAsignar =
        Reserva.nueva(TENANT, SUCURSAL, SERVICIO, CLIENTE, INICIO, 40, Money.cop(BigDecimal.TEN));
    Reserva otraDelBarbero = reservaDelBarbero(INICIO);
    when(reservas.findById(sinAsignar.getId())).thenReturn(Optional.of(sinAsignar));
    when(reservas.findActivasPorSucursalYRango(eq(SUCURSAL), any(), any()))
        .thenReturn(List.of(otraDelBarbero, sinAsignar));

    var dto =
        new IniciarReservaUseCase(reservas)
            .execute(new ReservaStaffCommand(sinAsignar.getId(), todo, BARBERO));

    assertThat(dto.estado()).isEqualTo("EN_PROGRESO");
    assertThat(dto.empleadoId()).isNull();
    verify(reservas).bloquearAgendaDeSucursal(SUCURSAL);
  }

  @Test
  void completar_congela_el_porcentaje_vigente_del_empleado() {
    Reserva enCurso = reservaDelBarbero(INICIO);
    enCurso.iniciar();
    when(reservas.findById(enCurso.getId())).thenReturn(Optional.of(enCurso));
    when(empleados.porcentajeDe(BARBERO))
        .thenReturn(Optional.of(PorcentajeComision.de(new BigDecimal("40"))));

    new CompletarReservaUseCase(
            reservas, mock(ApplicationEventPublisher.class), Clock.systemUTC(), empleados)
        .execute(new ReservaStaffCommand(enCurso.getId(), todo));

    assertThat(enCurso.getComision()).contains(PorcentajeComision.de(new BigDecimal("40")));
  }

  @Test
  void reporte_separa_sin_asignar_y_ordena_por_comision() {
    UUID bruno = UUID.randomUUID();
    when(empleados.nombres(any())).thenReturn(Map.of(BARBERO, "Andrés", bruno, "Bruno"));
    when(reservas.obtenerComisiones(any(), any(), any()))
        .thenReturn(
            List.of(
                new ComisionAgregada(BARBERO, 2, cop("60000"), cop("30000")),
                new ComisionAgregada(bruno, 3, cop("90000"), cop("40500")),
                new ComisionAgregada(null, 1, cop("20000"), cop("0"))));

    ComisionesDto dto =
        new ObtenerComisionesUseCase(reservas, empleados)
            .execute(new ComisionesQuery(INICIO, INICIO.plusSeconds(86400), null, todo));

    assertThat(dto.empleados())
        .extracting(ComisionesDto.Fila::nombre)
        .containsExactly("Bruno", "Andrés");
    assertThat(dto.serviciosSinAsignar()).isEqualTo(1);
    assertThat(dto.ventasSinAsignar()).isEqualByComparingTo("20000");
    assertThat(dto.totalComisiones()).isEqualByComparingTo("70500");
  }

  @Test
  void reporte_rechaza_rango_invertido() {
    assertThatThrownBy(
            () ->
                new ObtenerComisionesUseCase(reservas, empleados)
                    .execute(new ComisionesQuery(INICIO, INICIO.minusSeconds(1), null, todo)))
        .isInstanceOf(ValidationException.class);
  }

  private static Money cop(String monto) {
    return Money.cop(new BigDecimal(monto));
  }
}
