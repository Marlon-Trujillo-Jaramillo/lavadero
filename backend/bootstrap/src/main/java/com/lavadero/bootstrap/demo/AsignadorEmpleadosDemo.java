package com.lavadero.bootstrap.demo;

import com.lavadero.bootstrap.demo.DatosDemo.EmpleadoContexto;
import com.lavadero.bootstrap.demo.DatosDemo.ReservaDemo;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reparte las reservas del demo entre los empleados (spec 022) sin que ninguno atienda dos a la
 * vez: recorre por hora de inicio y da cada una, entre los empleados libres, al que lleva menos. Si
 * no hay ninguno libre queda sin asignar, y una de cada cuatro pendientes queda sin asignar a
 * propósito ("cualquiera"). Puro y determinista: la misma entrada da la misma asignación.
 */
final class AsignadorEmpleadosDemo {

  record Asignacion(UUID empleadoId, BigDecimal comisionPorcentaje) {}

  private AsignadorEmpleadosDemo() {}

  static Map<UUID, Asignacion> asignar(
      List<ReservaDemo> reservas, List<EmpleadoContexto> empleados) {
    Map<UUID, Asignacion> asignaciones = new HashMap<>();
    if (empleados.isEmpty()) {
      return asignaciones;
    }
    Instant[] libreDesde = new Instant[empleados.size()];
    int[] atendidas = new int[empleados.size()];
    List<ReservaDemo> ordenadas =
        reservas.stream()
            .filter(r -> !"CANCELADA".equals(r.estado()))
            .sorted(Comparator.comparing(ReservaDemo::inicio).thenComparing(ReservaDemo::id))
            .toList();
    int pendientes = 0;
    for (ReservaDemo r : ordenadas) {
      if ("PENDIENTE".equals(r.estado()) && pendientes++ % 4 == 0) {
        continue;
      }
      int elegido = -1;
      for (int i = 0; i < empleados.size(); i++) {
        boolean libre = libreDesde[i] == null || !libreDesde[i].isAfter(r.inicio());
        if (libre && (elegido < 0 || atendidas[i] < atendidas[elegido])) {
          elegido = i;
        }
      }
      if (elegido >= 0) {
        libreDesde[elegido] = r.fin();
        atendidas[elegido]++;
        EmpleadoContexto e = empleados.get(elegido);
        asignaciones.put(
            r.id(),
            new Asignacion(
                e.id(), "COMPLETADA".equals(r.estado()) ? e.comisionPorcentaje() : null));
      }
    }
    return asignaciones;
  }
}
