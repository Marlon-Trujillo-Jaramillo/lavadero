package com.lavadero.scheduling.domain.model.mantenimiento;

import java.util.UUID;

/** Modelo de lectura: la última vez que un vehículo recibió un servicio que tiene plan. */
public record UltimoServicioVehiculo(
    UUID vehiculoId,
    String placa,
    String marca,
    UUID servicioId,
    String servicioNombre,
    ServicioRealizado ultimo) {}
