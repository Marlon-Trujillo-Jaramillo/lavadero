package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.mantenimiento.UltimoServicioVehiculo;
import java.util.List;
import java.util.UUID;

/** Modelo de lectura para el semáforo de mantenimiento. */
public interface HistorialMantenimientoRepository {

  /**
   * Por cada vehículo activo y cada servicio con plan: la última reserva COMPLETADA de ese
   * servicio, con el kilometraje anotado en ella si lo hay. El último se elige en todo el tenant y
   * después se filtra: con {@code sucursalId}, solo los vehículos cuyo último servicio fue ahí
   * (null = todos).
   */
  List<UltimoServicioVehiculo> ultimosServiciosConPlan(UUID sucursalId);
}
