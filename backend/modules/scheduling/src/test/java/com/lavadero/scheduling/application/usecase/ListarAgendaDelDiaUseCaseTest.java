package com.lavadero.scheduling.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.lavadero.scheduling.application.command.AgendaDiaQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.ContactoAvisos;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.ContactoClienteRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.domain.Money;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** La agenda del staff trae el contacto del cliente: nombre siempre, celular solo con consent. */
class ListarAgendaDelDiaUseCaseTest {

  private static final UUID SUCURSAL = UUID.randomUUID();
  private static final Instant DESDE = Instant.parse("2026-12-01T05:00:00Z");
  private static final Instant HASTA = Instant.parse("2026-12-02T05:00:00Z");

  private final ReservaRepository reservas = mock(ReservaRepository.class);
  private final ContactoClienteRepository contactos = mock(ContactoClienteRepository.class);
  private final ListarAgendaDelDiaUseCase useCase =
      new ListarAgendaDelDiaUseCase(
          reservas,
          contactos,
          mock(com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository.class));
  private final AlcanceSucursal alcance = AlcanceSucursal.de(adminTenant());

  @Test
  void cadaReservaTraeElContactoDeSuCliente() {
    UUID conConsentimiento = UUID.randomUUID();
    UUID sinConsentimiento = UUID.randomUUID();
    Reserva deAna = reservaDe(conConsentimiento);
    Reserva deBeto = reservaDe(sinConsentimiento);
    Reserva otraDeAna = reservaDe(conConsentimiento);
    when(reservas.findPorSucursalYRango(SUCURSAL, DESDE, HASTA))
        .thenReturn(List.of(deAna, deBeto, otraDeAna));
    ContactoAvisos ana = new ContactoAvisos("Ana Pérez", "3001234567");
    ContactoAvisos beto = new ContactoAvisos("Beto Ruiz", null);
    when(contactos.contactosParaAvisos(anyCollection()))
        .thenReturn(Map.of(conConsentimiento, ana, sinConsentimiento, beto));

    List<ReservaDto> agenda = useCase.execute(new AgendaDiaQuery(SUCURSAL, DESDE, HASTA, alcance));

    assertThat(agenda)
        .extracting(ReservaDto::clienteNombre)
        .containsExactly("Ana Pérez", "Beto Ruiz", "Ana Pérez");
    assertThat(agenda)
        .extracting(ReservaDto::clienteTelefono)
        .containsExactly("3001234567", null, "3001234567");
  }

  @Test
  void unClienteSinContactoDejaLosCamposNulos() {
    Reserva reserva = reservaDe(UUID.randomUUID());
    when(reservas.findPorSucursalYRango(SUCURSAL, DESDE, HASTA)).thenReturn(List.of(reserva));

    List<ReservaDto> agenda = useCase.execute(new AgendaDiaQuery(SUCURSAL, DESDE, HASTA, alcance));

    assertThat(agenda).hasSize(1);
    assertThat(agenda.get(0).clienteNombre()).isNull();
    assertThat(agenda.get(0).clienteTelefono()).isNull();
  }

  private static PrincipalAutenticado adminTenant() {
    return new PrincipalAutenticado(
        UUID.randomUUID(), UUID.randomUUID(), null, Set.of("ADMIN_TENANT"), "jti");
  }

  private static Reserva reservaDe(UUID clienteId) {
    return Reserva.nueva(
        UUID.randomUUID(),
        SUCURSAL,
        UUID.randomUUID(),
        clienteId,
        DESDE.plusSeconds(3600),
        30,
        Money.de(new BigDecimal("15000"), "COP"));
  }
}
