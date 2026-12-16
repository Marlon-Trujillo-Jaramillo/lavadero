package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.EstadoMantenimientoQuery;
import com.lavadero.scheduling.application.dto.EstadoMantenimientoDto;
import com.lavadero.scheduling.domain.model.mantenimiento.CalculadoraMantenimiento;
import com.lavadero.scheduling.domain.model.mantenimiento.EvaluacionMantenimiento;
import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import com.lavadero.scheduling.domain.model.mantenimiento.UltimoServicioVehiculo;
import com.lavadero.scheduling.domain.repository.HistorialMantenimientoRepository;
import com.lavadero.scheduling.domain.repository.LecturaKilometrajeRepository;
import com.lavadero.scheduling.domain.repository.PlanMantenimientoRepository;
import com.lavadero.shared.application.UseCase;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Semáforo de mantenimiento preventivo (spec 032): por cada vehículo y servicio con plan, si está
 * vencido, próximo o al día, y cuándo se estima que le toca. Primero los vencidos, luego los
 * próximos, cada grupo por fecha estimada. Tres consultas en total, sin importar cuántos vehículos
 * haya (sin N+1).
 */
@Service
public class ListarEstadoMantenimientoUseCase
    implements UseCase<EstadoMantenimientoQuery, List<EstadoMantenimientoDto>> {

  private static final ZoneId ZONA = ZoneId.of("America/Bogota");

  private final PlanMantenimientoRepository planRepository;
  private final HistorialMantenimientoRepository historialRepository;
  private final LecturaKilometrajeRepository lecturaRepository;
  private final Clock reloj;

  public ListarEstadoMantenimientoUseCase(
      PlanMantenimientoRepository planRepository,
      HistorialMantenimientoRepository historialRepository,
      LecturaKilometrajeRepository lecturaRepository,
      Clock reloj) {
    this.planRepository = planRepository;
    this.historialRepository = historialRepository;
    this.lecturaRepository = lecturaRepository;
    this.reloj = reloj;
  }

  @Override
  @Transactional(readOnly = true)
  public List<EstadoMantenimientoDto> execute(EstadoMantenimientoQuery input) {
    UUID sucursalId = input.alcance().resolverFiltro(input.sucursalId());
    Map<UUID, PlanMantenimiento> planes =
        planRepository.listar().stream()
            .collect(Collectors.toMap(PlanMantenimiento::servicioId, Function.identity()));
    List<UltimoServicioVehiculo> historial =
        historialRepository.ultimosServiciosConPlan(sucursalId);
    Map<UUID, List<LecturaKilometraje>> lecturas =
        lecturaRepository
            .deVehiculos(historial.stream().map(UltimoServicioVehiculo::vehiculoId).toList())
            .stream()
            .collect(Collectors.groupingBy(LecturaKilometraje::vehiculoId));
    LocalDate hoy = LocalDate.now(reloj.withZone(ZONA));

    return historial.stream()
        .filter(h -> planes.containsKey(h.servicioId()))
        .map(
            h ->
                fila(
                    h,
                    CalculadoraMantenimiento.evaluar(
                        planes.get(h.servicioId()),
                        h.ultimo(),
                        lecturas.getOrDefault(h.vehiculoId(), List.of()),
                        hoy)))
        .sorted(
            Comparator.comparing(EstadoMantenimientoDto::estado)
                .thenComparing(
                    EstadoMantenimientoDto::fechaEstimada,
                    Comparator.nullsLast(Comparator.naturalOrder())))
        .toList();
  }

  private static EstadoMantenimientoDto fila(UltimoServicioVehiculo h, EvaluacionMantenimiento e) {
    return new EstadoMantenimientoDto(
        h.vehiculoId(),
        h.placa(),
        h.marca(),
        h.servicioId(),
        h.servicioNombre(),
        e.estado(),
        h.ultimo().fecha(),
        h.ultimo().kilometraje(),
        e.kmActual(),
        e.kmPorDia() == null ? null : (int) Math.round(e.kmPorDia()),
        e.vencimientoKm(),
        e.kmRestantes(),
        e.vencimientoFecha(),
        e.fechaEstimada());
  }
}
