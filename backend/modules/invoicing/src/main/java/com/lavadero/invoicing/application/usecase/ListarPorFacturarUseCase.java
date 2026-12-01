package com.lavadero.invoicing.application.usecase;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.ListarServiciosUseCase;
import com.lavadero.invoicing.application.command.PorFacturarQuery;
import com.lavadero.invoicing.application.dto.ReservaPorFacturarDto;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.scheduling.application.command.AgendaDiaQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.ListarAgendaDelDiaUseCase;
import com.lavadero.shared.application.UseCase;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicios completados en los últimos días que todavía no tienen factura, del más reciente al más
 * antiguo. Recorre la agenda de cada sucursal del alcance (la misma consulta del panel, con el
 * nombre del cliente) y descarta los ya facturados con UNA consulta.
 */
@Service
public class ListarPorFacturarUseCase
    implements UseCase<PorFacturarQuery, List<ReservaPorFacturarDto>> {

  private final ListarSucursalesUseCase listarSucursales;
  private final ListarAgendaDelDiaUseCase listarAgenda;
  private final ListarServiciosUseCase listarServicios;
  private final FacturaRepository facturaRepository;
  private final Clock reloj;

  public ListarPorFacturarUseCase(
      ListarSucursalesUseCase listarSucursales,
      ListarAgendaDelDiaUseCase listarAgenda,
      ListarServiciosUseCase listarServicios,
      FacturaRepository facturaRepository,
      Clock reloj) {
    this.listarSucursales = listarSucursales;
    this.listarAgenda = listarAgenda;
    this.listarServicios = listarServicios;
    this.facturaRepository = facturaRepository;
    this.reloj = reloj;
  }

  @Override
  @Transactional(readOnly = true)
  public List<ReservaPorFacturarDto> execute(PorFacturarQuery input) {
    Instant hasta = reloj.instant();
    Instant desde = hasta.minus(Duration.ofDays(input.dias()));
    UUID soloSucursal = input.alcance().resolverFiltro(null);

    List<ReservaDto> completadas = new ArrayList<>();
    for (SucursalDto sucursal : listarSucursales.execute(null)) {
      if (soloSucursal != null && !soloSucursal.equals(sucursal.id())) {
        continue;
      }
      listarAgenda
          .execute(new AgendaDiaQuery(sucursal.id(), desde, hasta, input.alcance()))
          .stream()
          .filter(r -> FacturarReservaUseCase.COMPLETADA.equals(r.estado()))
          .forEach(completadas::add);
    }
    if (completadas.isEmpty()) {
      return List.of();
    }
    Set<UUID> facturadas =
        facturaRepository.reservasFacturadas(completadas.stream().map(ReservaDto::id).toList());
    Map<UUID, String> servicios =
        listarServicios.execute(null).stream()
            .collect(Collectors.toMap(ServicioDto::id, ServicioDto::nombre, (a, b) -> a));
    Function<ReservaDto, ReservaPorFacturarDto> aDto =
        r ->
            new ReservaPorFacturarDto(
                r.id(),
                r.sucursalId(),
                servicios.getOrDefault(r.servicioId(), "Servicio"),
                r.clienteNombre(),
                r.fechaHoraInicio(),
                r.precio(),
                r.moneda());
    return completadas.stream()
        .filter(r -> !facturadas.contains(r.id()))
        .sorted(Comparator.comparing(ReservaDto::fechaHoraInicio).reversed())
        .map(aDto)
        .toList();
  }
}
