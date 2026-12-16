package com.lavadero.scheduling.application.dto;

import com.lavadero.scheduling.domain.model.mantenimiento.EstadoMantenimiento;
import java.time.LocalDate;
import java.util.UUID;

/** Una fila del semáforo: un vehículo y un servicio con plan. */
public record EstadoMantenimientoDto(
    UUID vehiculoId,
    String placa,
    String marca,
    UUID servicioId,
    String servicioNombre,
    EstadoMantenimiento estado,
    LocalDate ultimoServicioFecha,
    Integer ultimoServicioKm,
    Integer kmActual,
    Integer kmPorDia,
    Integer vencimientoKm,
    Integer kmRestantes,
    LocalDate vencimientoFecha,
    LocalDate fechaEstimada) {}
