package com.lavadero.assistant.application.usecase;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.scheduling.application.command.CancelarReservaCommand;
import com.lavadero.scheduling.application.command.CrearReservaCommand;
import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.scheduling.application.command.MisReservasQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.BuscarHorariosLibresUseCase;
import com.lavadero.scheduling.application.usecase.CancelarReservaUseCase;
import com.lavadero.scheduling.application.usecase.CrearReservaUseCase;
import com.lavadero.scheduling.application.usecase.ListarMisReservasUseCase;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerNegocioActualUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Lo único que el asistente puede hacer, siempre a nombre del cliente de la conversación y a través
 * de los casos de uso de los otros módulos (mismas validaciones, cupos y RLS que la app).
 *
 * <p>Privacidad: nada de lo que devuelve lleva nombre, correo ni teléfono de personas; solo
 * servicios, precios, sucursales y horarios. Es lo único que puede llegar a un modelo externo.
 */
@Component
public class HerramientasLavadero {

  private static final int MAX_RESERVAS = 5;

  private final BuscarServiciosActivosUseCase buscarServicios;
  private final ListarSucursalesUseCase listarSucursales;
  private final BuscarHorariosLibresUseCase buscarHorariosLibres;
  private final CrearReservaUseCase crearReserva;
  private final ListarMisReservasUseCase listarMisReservas;
  private final CancelarReservaUseCase cancelarReserva;
  private final ObtenerNegocioActualUseCase obtenerNegocioActual;
  private final Clock reloj;

  public HerramientasLavadero(
      BuscarServiciosActivosUseCase buscarServicios,
      ListarSucursalesUseCase listarSucursales,
      BuscarHorariosLibresUseCase buscarHorariosLibres,
      CrearReservaUseCase crearReserva,
      ListarMisReservasUseCase listarMisReservas,
      CancelarReservaUseCase cancelarReserva,
      ObtenerNegocioActualUseCase obtenerNegocioActual,
      Clock reloj) {
    this.buscarServicios = buscarServicios;
    this.listarSucursales = listarSucursales;
    this.buscarHorariosLibres = buscarHorariosLibres;
    this.crearReserva = crearReserva;
    this.listarMisReservas = listarMisReservas;
    this.cancelarReserva = cancelarReserva;
    this.obtenerNegocioActual = obtenerNegocioActual;
    this.reloj = reloj;
  }

  /** Vertical del negocio actual ("LAVADERO", "BARBERIA"): decide cómo se presenta el asistente. */
  public String vertical() {
    return obtenerNegocioActual.execute(null).vertical();
  }

  public List<ServicioDto> servicios() {
    return buscarServicios.execute(null).stream()
        .sorted(Comparator.comparing(ServicioDto::precio))
        .toList();
  }

  public List<SucursalDto> sucursales() {
    return listarSucursales.execute(null).stream()
        .sorted(Comparator.comparing(SucursalDto::nombre))
        .toList();
  }

  public List<Instant> horariosLibres(UUID servicioId, LocalDate fecha, UUID sucursalId) {
    return buscarHorariosLibres.execute(
        new HorariosLibresQuery(sucursalOPrincipal(sucursalId), servicioId, fecha));
  }

  public ReservaDto reservar(
      UUID clienteId, UUID servicioId, LocalDateTime fechaHora, UUID sucursalId) {
    Instant inicio = fechaHora.atZone(FormatoAsistente.ZONA).toInstant();
    if (!inicio.isAfter(reloj.instant())) {
      throw new ValidationException("Ese horario ya pasó");
    }
    return crearReserva.execute(
        new CrearReservaCommand(
            clienteId, sucursalOPrincipal(sucursalId), servicioId, inicio, null));
  }

  /** Próximas reservas del cliente (no las pasadas), la más cercana primero. */
  public List<ReservaDto> proximasReservas(UUID clienteId) {
    Instant ahora = reloj.instant();
    return listarMisReservas.execute(new MisReservasQuery(clienteId, ahora, 50)).stream()
        .filter(r -> r.fechaHoraInicio().isAfter(ahora))
        .filter(r -> !"CANCELADA".equals(r.estado()) && !"COMPLETADA".equals(r.estado()))
        .sorted(Comparator.comparing(ReservaDto::fechaHoraInicio))
        .limit(MAX_RESERVAS)
        .toList();
  }

  public ReservaDto cancelar(UUID clienteId, UUID reservaId) {
    return cancelarReserva.execute(
        new CancelarReservaCommand(reservaId, clienteId, false, AlcanceSucursal.todoElTenant()));
  }

  public String nombreServicio(UUID servicioId) {
    return servicios().stream()
        .filter(s -> s.id().equals(servicioId))
        .map(ServicioDto::nombre)
        .findFirst()
        .orElse("Servicio");
  }

  private UUID sucursalOPrincipal(UUID sucursalId) {
    if (sucursalId != null) {
      return sucursalId;
    }
    return sucursales().stream()
        .findFirst()
        .map(SucursalDto::id)
        .orElseThrow(() -> new ValidationException("El lavadero aún no tiene sucursales"));
  }
}
