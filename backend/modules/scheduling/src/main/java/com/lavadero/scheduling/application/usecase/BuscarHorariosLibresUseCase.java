package com.lavadero.scheduling.application.usecase;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.scheduling.domain.service.DisponibilidadService;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ObtenerSucursalPorIdUseCase;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Horarios de inicio libres para un servicio en una sucursal y un día: cada {@code paso} minutos
 * dentro del horario de atención, sin horarios ya pasados y respetando la capacidad simultánea de
 * la sucursal y, si se pide, la agenda de un empleado (spec 022) (la misma regla que aplica {@link
 * CrearReservaUseCase} al reservar, ver {@link DisponibilidadService}). Es una consulta: el cupo se
 * vuelve a validar con bloqueo al reservar.
 *
 * <p>La sucursal todavía no guarda su horario de atención, así que se usa uno global configurable
 * ({@code lavadero.agenda.*}, por defecto 8:00–18:00 hora de Colombia).
 */
@Service
public class BuscarHorariosLibresUseCase implements UseCase<HorariosLibresQuery, List<Instant>> {

  static final ZoneId ZONA = ZoneId.of("America/Bogota");

  private final ReservaRepository reservaRepository;
  private final ObtenerServicioPorIdUseCase obtenerServicioPorIdUseCase;
  private final ObtenerSucursalPorIdUseCase obtenerSucursalPorIdUseCase;
  private final EmpleadoAgendaRepository empleadoAgendaRepository;
  private final Clock reloj;
  private final LocalTime apertura;
  private final LocalTime cierre;
  private final Duration paso;

  public BuscarHorariosLibresUseCase(
      ReservaRepository reservaRepository,
      ObtenerServicioPorIdUseCase obtenerServicioPorIdUseCase,
      ObtenerSucursalPorIdUseCase obtenerSucursalPorIdUseCase,
      EmpleadoAgendaRepository empleadoAgendaRepository,
      Clock reloj,
      @Value("${lavadero.agenda.apertura:08:00}") String apertura,
      @Value("${lavadero.agenda.cierre:18:00}") String cierre,
      @Value("${lavadero.agenda.paso-minutos:30}") int pasoMinutos) {
    this.reservaRepository = reservaRepository;
    this.obtenerServicioPorIdUseCase = obtenerServicioPorIdUseCase;
    this.obtenerSucursalPorIdUseCase = obtenerSucursalPorIdUseCase;
    this.empleadoAgendaRepository = empleadoAgendaRepository;
    this.reloj = reloj;
    this.apertura = LocalTime.parse(apertura);
    this.cierre = LocalTime.parse(cierre);
    this.paso = Duration.ofMinutes(pasoMinutos);
  }

  @Override
  @Transactional(readOnly = true)
  public List<Instant> execute(HorariosLibresQuery input) {
    ServicioDto servicio = obtenerServicioPorIdUseCase.execute(input.servicioId());
    if (!servicio.activo()) {
      throw new ValidationException("El servicio '%s' no está activo".formatted(servicio.nombre()));
    }
    SucursalDto sucursal = obtenerSucursalPorIdUseCase.execute(input.sucursalId());
    UUID empleado = input.empleadoId();
    if (empleado != null) {
      EmpleadosDeReserva.exigirDeSucursal(empleadoAgendaRepository, empleado, input.sucursalId());
    }

    Instant desde = input.fecha().atTime(apertura).atZone(ZONA).toInstant();
    Instant hasta = input.fecha().atTime(cierre).atZone(ZONA).toInstant();
    Duration duracion = Duration.ofMinutes(servicio.duracionEstimadaMinutos());
    List<Reserva> activas =
        reservaRepository.findActivasPorSucursalYRango(input.sucursalId(), desde, hasta);
    Instant ahora = reloj.instant();

    List<Instant> libres = new ArrayList<>();
    for (Instant inicio = desde;
        !inicio.plus(duracion).isAfter(hasta);
        inicio = inicio.plus(paso)) {
      Instant fin = inicio.plus(duracion);
      if (inicio.isAfter(ahora)
          && DisponibilidadService.hayCupo(sucursal.capacidadSimultanea(), activas, inicio, fin)
          && (empleado == null
              || DisponibilidadService.empleadoLibre(empleado, activas, inicio, fin, null))) {
        libres.add(inicio);
      }
    }
    return libres;
  }
}
