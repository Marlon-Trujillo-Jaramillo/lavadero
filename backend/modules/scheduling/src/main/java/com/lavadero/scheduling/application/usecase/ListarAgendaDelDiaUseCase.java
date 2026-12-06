package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.AgendaDiaQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.domain.model.ContactoAvisos;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.ContactoClienteRepository;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Agenda de una sucursal para un rango de tiempo (típicamente un día) — vista de empleado. Cada
 * reserva trae el nombre del cliente y, solo si aceptó avisos por WhatsApp, su celular (spec 015).
 */
@Service
public class ListarAgendaDelDiaUseCase implements UseCase<AgendaDiaQuery, List<ReservaDto>> {

  private final ReservaRepository reservaRepository;
  private final ContactoClienteRepository contactoClienteRepository;
  private final EmpleadoAgendaRepository empleadoAgendaRepository;

  public ListarAgendaDelDiaUseCase(
      ReservaRepository reservaRepository,
      ContactoClienteRepository contactoClienteRepository,
      EmpleadoAgendaRepository empleadoAgendaRepository) {
    this.reservaRepository = reservaRepository;
    this.contactoClienteRepository = contactoClienteRepository;
    this.empleadoAgendaRepository = empleadoAgendaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public List<ReservaDto> execute(AgendaDiaQuery input) {
    input.alcance().verificar(input.sucursalId());
    List<Reserva> reservas =
        reservaRepository.findPorSucursalYRango(input.sucursalId(), input.desde(), input.hasta());
    List<UUID> clientes = reservas.stream().map(Reserva::getClienteId).distinct().toList();
    Map<UUID, ContactoAvisos> contactos = contactoClienteRepository.contactosParaAvisos(clientes);
    return EmpleadosDeReserva.conNombres(
        reservas.stream().map(reserva -> conContacto(reserva, contactos)).toList(),
        empleadoAgendaRepository);
  }

  private static ReservaDto conContacto(Reserva reserva, Map<UUID, ContactoAvisos> contactos) {
    ReservaDto dto = ReservaMapper.toDto(reserva);
    ContactoAvisos contacto = contactos.get(reserva.getClienteId());
    return contacto == null ? dto : dto.conContacto(contacto.nombre(), contacto.telefono());
  }
}
