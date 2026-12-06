package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerTenantPorSlugUseCase;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Spec 020, Fase 1: datos públicos de un negocio, leídos con el tenant de ESE negocio. */
class ObtenerNegocioPublicoUseCaseTest {

  private static final UUID NEGOCIO = UUID.randomUUID();
  private static final UUID OTRO = UUID.randomUUID();

  private final ObtenerTenantPorSlugUseCase porSlug = mock(ObtenerTenantPorSlugUseCase.class);
  private final BuscarServiciosActivosUseCase servicios = mock(BuscarServiciosActivosUseCase.class);
  private final ListarSucursalesUseCase sucursales = mock(ListarSucursalesUseCase.class);
  private final List<Optional<UUID>> tenantDuranteLecturas = new ArrayList<>();

  private final ObtenerNegocioPublicoUseCase useCase =
      new ObtenerNegocioPublicoUseCase(porSlug, servicios, sucursales, "08:00", "18:00");

  @AfterEach
  void limpiar() {
    TenantContext.clear();
  }

  private void conNegocio() {
    when(porSlug.execute("navaja"))
        .thenReturn(new TenantResumenDto(NEGOCIO, "navaja", "Navaja", "BARBERIA"));
    when(servicios.execute(any()))
        .thenAnswer(
            i -> {
              tenantDuranteLecturas.add(TenantContext.get());
              return List.of(
                  new ServicioDto(
                      UUID.randomUUID(),
                      "Fade",
                      "Degradado",
                      40,
                      new BigDecimal("30000"),
                      "COP",
                      true));
            });
    when(sucursales.execute(any()))
        .thenAnswer(
            i -> {
              tenantDuranteLecturas.add(TenantContext.get());
              return List.of(new SucursalDto(UUID.randomUUID(), "Sede", "Calle 45", 3));
            });
  }

  @Test
  void lee_servicios_y_sucursales_con_el_tenant_del_slug_y_lo_suelta_al_final() {
    conNegocio();

    var dto = useCase.execute("navaja");

    assertThat(tenantDuranteLecturas).containsOnly(Optional.of(NEGOCIO)).hasSize(2);
    assertThat(TenantContext.get()).isEmpty();
    assertThat(dto.nombre()).isEqualTo("Navaja");
    assertThat(dto.vertical()).isEqualTo("BARBERIA");
    assertThat(dto.apertura()).isEqualTo("08:00");
    assertThat(dto.cierre()).isEqualTo("18:00");
    assertThat(dto.servicios())
        .singleElement()
        .satisfies(
            s -> {
              assertThat(s.nombre()).isEqualTo("Fade");
              assertThat(s.duracionMinutos()).isEqualTo(40);
            });
    assertThat(dto.sucursales())
        .containsExactly(
            new com.lavadero.scheduling.application.dto.NegocioPublicoDto.Sucursal(
                "Sede", "Calle 45"));
  }

  @Test
  void quien_llama_con_sesion_en_otro_negocio_recupera_su_tenant_al_terminar() {
    conNegocio();
    TenantContext.set(OTRO);

    useCase.execute("navaja");

    assertThat(tenantDuranteLecturas).containsOnly(Optional.of(NEGOCIO));
    assertThat(TenantContext.get()).contains(OTRO);
  }

  @Test
  void si_una_lectura_falla_no_queda_fijado_el_tenant_del_negocio() {
    when(porSlug.execute("navaja"))
        .thenReturn(new TenantResumenDto(NEGOCIO, "navaja", "Navaja", "BARBERIA"));
    when(servicios.execute(any())).thenThrow(new IllegalStateException("caída"));

    assertThatThrownBy(() -> useCase.execute("navaja")).isInstanceOf(IllegalStateException.class);
    assertThat(TenantContext.get()).isEmpty();
  }

  @Test
  void un_slug_con_formato_invalido_es_404_sin_consultar_nada() {
    for (String malo : new String[] {"", "A-Mayus", "con espacio", "-guion", "a/../b", null}) {
      assertThatThrownBy(() -> useCase.execute(malo)).isInstanceOf(NotFoundException.class);
    }
    verifyNoInteractions(porSlug, servicios, sucursales);
  }
}
