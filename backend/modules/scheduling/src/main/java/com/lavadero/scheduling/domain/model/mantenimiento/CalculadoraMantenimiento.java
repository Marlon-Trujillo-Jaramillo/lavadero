package com.lavadero.scheduling.domain.model.mantenimiento;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Regla pura (sin Spring ni base de datos) que decide el semáforo de mantenimiento de un vehículo
 * para un plan. Ver docs/specs/035-mantenimiento-preventivo.md.
 *
 * <ol>
 *   <li>Vencimiento por km = km del último servicio + intervalo. Vencimiento por tiempo = fecha del
 *       último servicio + intervalo en días.
 *   <li>Ritmo = (última lectura − primera) / días entre ellas. Necesita dos lecturas separadas al
 *       menos un día; si no, no se estima.
 *   <li>Fecha estimada = lo que llegue primero entre la fecha por tiempo y hoy + km restantes /
 *       ritmo.
 *   <li>VENCIDO si ya se pasó el km o la fecha; PRÓXIMO si faltan ≤ 15 días (estimados) o ≤ 10 %
 *       del intervalo en km; si no, AL_DÍA. Un plan solo por km sin lectura queda SIN_DATOS.
 * </ol>
 */
public final class CalculadoraMantenimiento {

  static final int DIAS_AVISO = 15;
  static final double FRACCION_KM_AVISO = 0.10;
  private static final double SEGUNDOS_POR_DIA = 86_400d;

  private CalculadoraMantenimiento() {}

  public static EvaluacionMantenimiento evaluar(
      PlanMantenimiento plan,
      ServicioRealizado ultimo,
      List<LecturaKilometraje> lecturas,
      LocalDate hoy) {
    List<LecturaKilometraje> ordenadas =
        lecturas.stream().sorted(Comparator.comparing(LecturaKilometraje::registradaEn)).toList();
    Integer kmActual = ordenadas.isEmpty() ? null : ordenadas.getLast().kilometraje();
    Double kmPorDia = ritmo(ordenadas);

    Integer vencimientoKm =
        plan.intervaloKm() != null && ultimo.kilometraje() != null
            ? ultimo.kilometraje() + plan.intervaloKm()
            : null;
    Integer kmRestantes =
        vencimientoKm != null && kmActual != null ? vencimientoKm - kmActual : null;
    LocalDate vencimientoFecha =
        plan.intervaloDias() != null ? ultimo.fecha().plusDays(plan.intervaloDias()) : null;

    LocalDate fechaPorKm = null;
    if (kmRestantes != null && kmPorDia != null && kmPorDia > 0) {
      fechaPorKm = hoy.plusDays((long) Math.ceil(Math.max(kmRestantes, 0) / kmPorDia));
    }
    LocalDate fechaEstimada = primera(vencimientoFecha, fechaPorKm);

    return new EvaluacionMantenimiento(
        estado(plan, hoy, kmRestantes, vencimientoFecha, fechaEstimada),
        kmActual,
        kmPorDia,
        vencimientoKm,
        kmRestantes,
        vencimientoFecha,
        fechaEstimada);
  }

  private static EstadoMantenimiento estado(
      PlanMantenimiento plan,
      LocalDate hoy,
      Integer kmRestantes,
      LocalDate vencimientoFecha,
      LocalDate fechaEstimada) {
    if (kmRestantes == null && vencimientoFecha == null) {
      return EstadoMantenimiento.SIN_DATOS;
    }
    boolean vencidoPorKm = kmRestantes != null && kmRestantes <= 0;
    boolean vencidoPorFecha = vencimientoFecha != null && !vencimientoFecha.isAfter(hoy);
    if (vencidoPorKm || vencidoPorFecha) {
      return EstadoMantenimiento.VENCIDO;
    }
    boolean cercaPorKm =
        kmRestantes != null && kmRestantes <= plan.intervaloKm() * FRACCION_KM_AVISO;
    boolean cercaPorFecha =
        fechaEstimada != null && !fechaEstimada.isAfter(hoy.plusDays(DIAS_AVISO));
    return cercaPorKm || cercaPorFecha ? EstadoMantenimiento.PROXIMO : EstadoMantenimiento.AL_DIA;
  }

  private static Double ritmo(List<LecturaKilometraje> ordenadas) {
    if (ordenadas.size() < 2) {
      return null;
    }
    LecturaKilometraje primera = ordenadas.getFirst();
    LecturaKilometraje ultima = ordenadas.getLast();
    double dias =
        Duration.between(primera.registradaEn(), ultima.registradaEn()).toSeconds()
            / SEGUNDOS_POR_DIA;
    if (dias < 1) {
      return null;
    }
    return (ultima.kilometraje() - primera.kilometraje()) / dias;
  }

  private static LocalDate primera(LocalDate a, LocalDate b) {
    if (a == null) {
      return b;
    }
    if (b == null) {
      return a;
    }
    return a.isBefore(b) ? a : b;
  }
}
