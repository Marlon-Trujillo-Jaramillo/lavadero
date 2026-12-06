package com.lavadero.scheduling.domain.service;

import com.lavadero.scheduling.domain.model.Reserva;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Servicio de dominio (sin estado, sin I/O): dado cuántas reservas activas ya solapan un horario y
 * la capacidad simultánea de la sucursal, decide si hay cupo. El caso de uso es quien carga las
 * reservas activas del rango (vía {@code ReservaRepository}) y la capacidad (vía {@code
 * SucursalRepository}, tenant-management) — este servicio no conoce ningún repositorio.
 */
public final class DisponibilidadService {

  private DisponibilidadService() {}

  public static boolean hayCupo(
      int capacidadSimultanea,
      List<Reserva> reservasActivasDeLaSucursal,
      Instant nuevaInicio,
      Instant nuevaFin) {
    long solapadas =
        reservasActivasDeLaSucursal.stream()
            .filter(
                r -> seSolapan(r.getFechaHoraInicio(), r.getFechaHoraFin(), nuevaInicio, nuevaFin))
            .count();
    return solapadas < capacidadSimultanea;
  }

  /**
   * ¿{@code empleadoId} está libre en [nuevaInicio, nuevaFin)? {@code reservaExcluida} (opcional)
   * no cuenta: es la propia reserva cuando se reasigna.
   */
  public static boolean empleadoLibre(
      UUID empleadoId,
      List<Reserva> reservasActivasDeLaSucursal,
      Instant nuevaInicio,
      Instant nuevaFin,
      UUID reservaExcluida) {
    return reservasActivasDeLaSucursal.stream()
        .filter(r -> !r.getId().equals(reservaExcluida))
        .noneMatch(r -> r.ocupaA(empleadoId, nuevaInicio, nuevaFin));
  }

  private static boolean seSolapan(Instant aInicio, Instant aFin, Instant bInicio, Instant bFin) {
    return aInicio.isBefore(bFin) && bInicio.isBefore(aFin);
  }
}
