package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerTenantPorSlugUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Spec 026: horarios libres de un negocio sin sesión, leídos con el tenant de ESE negocio. */
class ObtenerHorariosLibresPublicosUseCaseTest {

  private static final UUID NEGOCIO = UUID.randomUUID();
  private static final UUID OTRO = UUID.randomUUID();
  private static final UUID PRINCIPAL = UUID.randomUUID();
  private static final UUID SERVICIO = UUID.randomUUID();

  /** Miércoles 9 dic 2026, 10:00 en Bogotá. */
  private static final Clock RELOJ =
      Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), ZoneId.of("America/Bogota"));

  private final ObtenerTenantPorSlugUseCase porSlug = mock(ObtenerTenantPorSlugUseCase.class);
  private final ListarSucursalesUseCase sucursales = mock(ListarSucursalesUseCase.class);
  private final BuscarHorariosLibresUseCase horarios = mock(BuscarHorariosLibresUseCase.class);
  private final List<Optional<UUID>> tenantDuranteLecturas = new ArrayList<>();

  private final ObtenerHorariosLibresPublicosUseCase useCase =
      new ObtenerHorariosLibresPublicosUseCase(porSlug, sucursales, horarios, RELOJ);

  @AfterEach
  void limpiar() {
    TenantContext.clear();
  }

  private void conNegocio() {
    when(porSlug.execute("navaja"))
        .thenReturn(new TenantResumenDto(NEGOCIO, "navaja", "Navaja", "BARBERIA"));
    when(sucursales.execute(any()))
        .thenAnswer(
            i -> {
              tenantDuranteLecturas.add(TenantContext.get());
              return List.of(
                  new SucursalDto(PRINCIPAL, "Sede", "Calle 45", 3),
                  new SucursalDto(UUID.randomUUID(), "Otra", null, 1));
            });
    when(horarios.execute(any()))
        .thenAnswer(
            i -> {
              tenantDuranteLecturas.add(TenantContext.get());
              return List.of(Instant.parse("2026-12-10T15:00:00Z"));
            });
  }

  @Test
  void consulta_la_sucursal_principal_con_el_tenant_del_slug_y_lo_suelta_al_final() {
    conNegocio();
    TenantContext.set(OTRO);

    var libres = useCase.execute("navaja", SERVICIO, LocalDate.of(2026, 12, 10));

    assertThat(libres).containsExactly(Instant.parse("2026-12-10T15:00:00Z"));
    assertThat(tenantDuranteLecturas).containsOnly(Optional.of(NEGOCIO)).hasSize(2);
    assertThat(TenantContext.get()).contains(OTRO);
    ArgumentCaptor<HorariosLibresQuery> query = ArgumentCaptor.forClass(HorariosLibresQuery.class);
    org.mockito.Mockito.verify(horarios).execute(query.capture());
    assertThat(query.getValue())
        .isEqualTo(new HorariosLibresQuery(PRINCIPAL, SERVICIO, LocalDate.of(2026, 12, 10)));
  }

  @Test
  void hoy_y_hasta_13_dias_despues_se_aceptan() {
    conNegocio();
    useCase.execute("navaja", SERVICIO, LocalDate.of(2026, 12, 9));
    useCase.execute("navaja", SERVICIO, LocalDate.of(2026, 12, 22));
  }

  @Test
  void ayer_o_mas_de_13_dias_adelante_es_400_sin_consultar_nada() {
    for (LocalDate fecha : List.of(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 23))) {
      assertThatThrownBy(() -> useCase.execute("navaja", SERVICIO, fecha))
          .isInstanceOf(ValidationException.class);
    }
    verifyNoInteractions(porSlug, sucursales, horarios);
  }

  @Test
  void slug_invalido_es_404_sin_consultar_nada() {
    assertThatThrownBy(() -> useCase.execute("A B", SERVICIO, LocalDate.of(2026, 12, 10)))
        .isInstanceOf(NotFoundException.class);
    verifyNoInteractions(porSlug, sucursales, horarios);
  }

  @Test
  void si_la_consulta_falla_el_tenant_del_negocio_no_queda_fijado() {
    conNegocio();
    when(horarios.execute(any())).thenThrow(NotFoundException.de("Servicio", SERVICIO));

    assertThatThrownBy(() -> useCase.execute("navaja", SERVICIO, LocalDate.of(2026, 12, 10)))
        .isInstanceOf(NotFoundException.class);
    assertThat(TenantContext.get()).isEmpty();
  }

  @Test
  void un_negocio_sin_sucursales_no_tiene_horarios() {
    when(porSlug.execute("navaja"))
        .thenReturn(new TenantResumenDto(NEGOCIO, "navaja", "Navaja", "BARBERIA"));
    when(sucursales.execute(any())).thenReturn(List.of());

    assertThat(useCase.execute("navaja", SERVICIO, LocalDate.of(2026, 12, 10))).isEmpty();
    verifyNoInteractions(horarios);
  }
}
