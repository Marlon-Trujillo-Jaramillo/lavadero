package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.mantenimiento.UltimoServicioVehiculo;
import java.util.List;
import java.util.UUID;

/** Modelo de lectura para el semáforo de mantenimiento. */
public interface HistorialMantenimientoRepository {

  /**
   * Por cada vehículo activo y cada servicio con plan: la última reserva COMPLETADA de ese
   * servicio, con el kilometraje anotado en ella si lo hay. {@code sucursalId} null = todo el
   * tenant.
   */
  List<UltimoServicioVehiculo> ultimosServiciosConPlan(UUID sucursalId);
}
