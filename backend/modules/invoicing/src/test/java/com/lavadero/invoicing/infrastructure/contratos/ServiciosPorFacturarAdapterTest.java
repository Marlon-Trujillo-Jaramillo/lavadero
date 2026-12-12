package com.lavadero.invoicing.infrastructure.contratos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.invoicing.application.command.PorFacturarQuery;
import com.lavadero.invoicing.application.dto.ReservaPorFacturarDto;
import com.lavadero.invoicing.application.usecase.ListarPorFacturarUseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ServiciosPorFacturarAdapterTest {

  private final ListarPorFacturarUseCase porFacturar = mock(ListarPorFacturarUseCase.class);
  private final ServiciosPorFacturarAdapter adapter = new ServiciosPorFacturarAdapter(porFacturar);

  @Test
  void pasaElAlcanceYLosDiasYNoCopiaElCliente() {
    AlcanceSucursal alcance = AlcanceSucursal.todoElTenant();
    Instant fecha = Instant.parse("2026-12-09T20:00:00Z");
    when(porFacturar.execute(any()))
        .thenReturn(
            List.of(
                new ReservaPorFacturarDto(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    "Fade",
                    "Ana Pérez",
                    fecha,
                    new BigDecimal("25000"),
                    "COP")));

    var servicios = adapter.listar(alcance, 30);

    assertThat(servicios).hasSize(1);
    assertThat(servicios.get(0).servicio()).isEqualTo("Fade");
    assertThat(servicios.get(0).fecha()).isEqualTo(fecha);
    assertThat(servicios.get(0).precio()).isEqualByComparingTo("25000");
    assertThat(servicios.toString()).doesNotContain("Ana");
    ArgumentCaptor<PorFacturarQuery> q = ArgumentCaptor.forClass(PorFacturarQuery.class);
    verify(porFacturar).execute(q.capture());
    assertThat(q.getValue().alcance()).isSameAs(alcance);
    assertThat(q.getValue().dias()).isEqualTo(30);
  }
}
