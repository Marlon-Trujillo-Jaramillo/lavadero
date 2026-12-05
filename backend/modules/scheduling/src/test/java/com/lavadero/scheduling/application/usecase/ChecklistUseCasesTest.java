package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.scheduling.application.command.MarcarChecklistItemCommand;
import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ChecklistItemDto;
import com.lavadero.scheduling.domain.model.ChecklistItem;
import com.lavadero.scheduling.domain.model.ChecklistItemTipo;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.ChecklistItemRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.application.usecase.ObtenerNegocioActualUseCase;
import com.lavadero.tenant.domain.model.Vertical;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChecklistUseCasesTest {

  private static final UUID TENANT_ID = UUID.randomUUID();
  private static final UUID RESERVA_ID = UUID.randomUUID();

  private final ReservaRepository reservas = mock(ReservaRepository.class);
  private final ChecklistItemRepository checklistItems = mock(ChecklistItemRepository.class);
  private final ObtenerNegocioActualUseCase negocio = mock(ObtenerNegocioActualUseCase.class);

  @BeforeEach
  void setUp() {
    Reserva reserva = mock(Reserva.class);
    when(reservas.findById(RESERVA_ID)).thenReturn(Optional.of(reserva));
  }

  @Test
  void obtenerDevuelveLaListaDeLavaderoYOcultaTiposDeOtraVertical() {
    verticalActual(Vertical.LAVADERO);
    ChecklistItem exterior = item(ChecklistItemTipo.EXTERIOR_LAVADO, true);
    ChecklistItem corte = item(ChecklistItemTipo.CORTE, true);
    when(checklistItems.findByReservaId(RESERVA_ID)).thenReturn(List.of(exterior, corte));

    List<ChecklistItemDto> resultado = obtener().execute(comando());

    assertThat(resultado)
        .extracting(ChecklistItemDto::tipo)
        .containsExactly(
            "EXTERIOR_LAVADO", "INTERIOR_ASPIRADO", "LLANTAS", "SECADO", "AROMATIZANTE");
    assertThat(resultado)
        .extracting(ChecklistItemDto::label)
        .containsExactly(
            "Exterior lavado", "Interior aspirado", "Llantas", "Secado", "Aromatizante");
    assertThat(resultado.getFirst().completado()).isTrue();
  }

  @Test
  void obtenerDevuelveLaListaDeBarberiaYOcultaTiposDeLavadero() {
    verticalActual(Vertical.BARBERIA);
    ChecklistItem corte = item(ChecklistItemTipo.CORTE, true);
    ChecklistItem exterior = item(ChecklistItemTipo.EXTERIOR_LAVADO, true);
    when(checklistItems.findByReservaId(RESERVA_ID)).thenReturn(List.of(corte, exterior));

    List<ChecklistItemDto> resultado = obtener().execute(comando());

    assertThat(resultado)
        .extracting(ChecklistItemDto::tipo)
        .containsExactly("CONSULTA_ESTILO", "CORTE", "BARBA", "LAVADO_PEINADO", "ESTACION_LIMPIA");
    assertThat(resultado)
        .extracting(ChecklistItemDto::label)
        .containsExactly(
            "Consulta de estilo",
            "Corte",
            "Barba y perfilado",
            "Lavado y peinado",
            "Estación desinfectada");
    assertThat(resultado.get(1).completado()).isTrue();
  }

  @Test
  void marcarUnTipoValidoLoGuardaYNoReexponeFilasDeOtraVertical() {
    verticalActual(Vertical.BARBERIA);
    ChecklistItem corte = item(ChecklistItemTipo.CORTE, false);
    ChecklistItem exterior = item(ChecklistItemTipo.EXTERIOR_LAVADO, true);
    when(checklistItems.findByReservaIdAndTipo(RESERVA_ID, ChecklistItemTipo.CORTE))
        .thenReturn(Optional.of(corte));
    when(checklistItems.findByReservaId(RESERVA_ID)).thenReturn(List.of(corte, exterior));
    when(checklistItems.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    List<ChecklistItemDto> resultado =
        marcar()
            .execute(
                new MarcarChecklistItemCommand(
                    RESERVA_ID, ChecklistItemTipo.CORTE, true, AlcanceSucursal.todoElTenant()));

    verify(checklistItems).save(corte);
    assertThat(corte.isCompletado()).isTrue();
    assertThat(resultado).extracting(ChecklistItemDto::tipo).doesNotContain("EXTERIOR_LAVADO");
    assertThat(resultado.get(1).completado()).isTrue();
  }

  @Test
  void marcarUnTipoDeOtraVerticalFallaAntesDeConsultarloOGuardarlo() {
    verticalActual(Vertical.BARBERIA);

    assertThatThrownBy(
            () ->
                marcar()
                    .execute(
                        new MarcarChecklistItemCommand(
                            RESERVA_ID,
                            ChecklistItemTipo.EXTERIOR_LAVADO,
                            true,
                            AlcanceSucursal.todoElTenant())))
        .isInstanceOf(ValidationException.class);

    verify(checklistItems, never()).findByReservaIdAndTipo(any(), any());
    verify(checklistItems, never()).save(any());
  }

  private ObtenerChecklistUseCase obtener() {
    return new ObtenerChecklistUseCase(reservas, checklistItems, negocio);
  }

  private MarcarChecklistItemUseCase marcar() {
    return new MarcarChecklistItemUseCase(reservas, checklistItems, negocio);
  }

  private ReservaStaffCommand comando() {
    return new ReservaStaffCommand(RESERVA_ID, AlcanceSucursal.todoElTenant());
  }

  private void verticalActual(Vertical vertical) {
    when(negocio.execute(null))
        .thenReturn(new TenantResumenDto(TENANT_ID, "negocio", "Negocio", vertical.name()));
  }

  private static ChecklistItem item(ChecklistItemTipo tipo, boolean completado) {
    return new ChecklistItem(
        UUID.randomUUID(),
        TENANT_ID,
        RESERVA_ID,
        tipo,
        completado,
        completado ? Instant.parse("2026-12-05T10:00:00Z") : null);
  }
}
