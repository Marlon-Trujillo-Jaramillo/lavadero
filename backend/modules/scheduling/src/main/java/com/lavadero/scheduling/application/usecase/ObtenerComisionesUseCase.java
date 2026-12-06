package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.ComisionesQuery;
import com.lavadero.scheduling.application.dto.ComisionesDto;
import com.lavadero.scheduling.domain.model.ComisionAgregada;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.ValidationException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comisiones por empleado de las reservas COMPLETADA en un rango, con el porcentaje congelado en
 * cada reserva (spec 022). Mismo rango y alcance que el resumen de ventas.
 */
@Service
public class ObtenerComisionesUseCase implements UseCase<ComisionesQuery, ComisionesDto> {

  private final ReservaRepository reservaRepository;
  private final EmpleadoAgendaRepository empleadoAgendaRepository;

  public ObtenerComisionesUseCase(
      ReservaRepository reservaRepository, EmpleadoAgendaRepository empleadoAgendaRepository) {
    this.reservaRepository = reservaRepository;
    this.empleadoAgendaRepository = empleadoAgendaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public ComisionesDto execute(ComisionesQuery input) {
    if (!input.desde().isBefore(input.hasta())) {
      throw new ValidationException("'desde' no puede ser posterior a 'hasta'");
    }
    if (Duration.between(input.desde(), input.hasta())
            .compareTo(ObtenerResumenVentasUseCase.RANGO_MAXIMO)
        > 0) {
      throw new ValidationException("El rango del reporte no puede superar 366 días");
    }
    UUID sucursalId = input.alcance().resolverFiltro(input.sucursalId());
    List<ComisionAgregada> agregadas =
        reservaRepository.obtenerComisiones(input.desde(), input.hasta(), sucursalId);

    List<UUID> ids =
        agregadas.stream().map(ComisionAgregada::empleadoId).filter(Objects::nonNull).toList();
    Map<UUID, String> nombres = empleadoAgendaRepository.nombres(ids);

    List<ComisionesDto.Fila> filas =
        agregadas.stream()
            .filter(a -> a.empleadoId() != null)
            .map(
                a ->
                    new ComisionesDto.Fila(
                        a.empleadoId(),
                        nombres.getOrDefault(a.empleadoId(), "—"),
                        a.servicios(),
                        a.ventas().monto(),
                        a.comision().monto()))
            .sorted(Comparator.comparing(ComisionesDto.Fila::comision).reversed())
            .toList();
    ComisionAgregada sinAsignar =
        agregadas.stream().filter(a -> a.empleadoId() == null).findFirst().orElse(null);
    String moneda =
        agregadas.isEmpty() ? "COP" : agregadas.getFirst().ventas().moneda().getCurrencyCode();
    return new ComisionesDto(
        moneda,
        filas,
        sinAsignar == null ? 0 : sinAsignar.servicios(),
        sinAsignar == null ? BigDecimal.ZERO : sinAsignar.ventas().monto(),
        filas.stream().map(ComisionesDto.Fila::comision).reduce(BigDecimal.ZERO, BigDecimal::add));
  }
}
