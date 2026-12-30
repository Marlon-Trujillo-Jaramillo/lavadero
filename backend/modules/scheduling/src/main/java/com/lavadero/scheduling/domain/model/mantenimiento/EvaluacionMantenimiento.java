package com.lavadero.scheduling.domain.model.mantenimiento;

import java.time.LocalDate;

/**
 * Resultado de {@link CalculadoraMantenimiento}. Los campos que no se pueden calcular con los datos
 * disponibles van en {@code null} (p. ej. sin plan en km no hay {@code vencimientoKm}).
 *
 * @param kmActual última lectura del odómetro
 * @param kmPorDia ritmo de uso del vehículo, calculado con sus lecturas
 * @param vencimientoKm kilometraje en el que toca el siguiente servicio
 * @param kmRestantes cuántos km faltan (negativo si ya se pasó)
 * @param vencimientoFecha fecha en la que toca por tiempo
 * @param fechaEstimada cuándo va a tocar de verdad: lo primero entre la fecha por tiempo y la fecha
 *     en que, a su ritmo, el vehículo llegará al kilometraje
 */
public record EvaluacionMantenimiento(
    EstadoMantenimiento estado,
    Integer kmActual,
    Double kmPorDia,
    Integer vencimientoKm,
    Integer kmRestantes,
    LocalDate vencimientoFecha,
    LocalDate fechaEstimada) {}
