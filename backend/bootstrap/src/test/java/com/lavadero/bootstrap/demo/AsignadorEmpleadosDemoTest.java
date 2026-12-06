package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.EmpleadoContexto;
import com.lavadero.bootstrap.demo.DatosDemo.ReservaDemo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AsignadorEmpleadosDemoTest {

  private static final List<EmpleadoContexto> BARBEROS =
      List.of(
          new EmpleadoContexto(UUID.randomUUID(), new BigDecimal("50")),
          new EmpleadoContexto(UUID.randomUUID(), new BigDecimal("45")),
          new EmpleadoContexto(UUID.randomUUID(), new BigDecimal("40")));

  private static List<ReservaDemo> reservas() {
    var ctx = new ContextoDemo(UUID.randomUUID(), UUID.randomUUID(), 3, null, "COP");
    var ahora = LocalDateTime.of(2026, 12, 2, 10, 20).toInstant(ZoneOffset.ofHours(-5));
    return new GeneradorDatosDemo(Clock.fixed(ahora, ZoneOffset.UTC)).generar(ctx).reservas();
  }

  @Test
  void ningun_empleado_atiende_dos_reservas_a_la_vez() {
    List<ReservaDemo> reservas = reservas();
    Map<UUID, AsignadorEmpleadosDemo.Asignacion> asignadas =
        AsignadorEmpleadosDemo.asignar(reservas, BARBEROS);

    assertThat(asignadas).isNotEmpty();
    for (ReservaDemo a : reservas) {
      for (ReservaDemo b : reservas) {
        if (a == b || !asignadas.containsKey(a.id()) || !asignadas.containsKey(b.id())) {
          continue;
        }
        boolean mismo =
            asignadas.get(a.id()).empleadoId().equals(asignadas.get(b.id()).empleadoId());
        boolean solapan = a.inicio().isBefore(b.fin()) && b.inicio().isBefore(a.fin());
        assertThat(mismo && solapan).as("%s y %s", a.id(), b.id()).isFalse();
      }
    }
  }

  @Test
  void solo_las_completadas_congelan_porcentaje_y_las_canceladas_no_se_asignan() {
    List<ReservaDemo> reservas = reservas();
    var asignadas = AsignadorEmpleadosDemo.asignar(reservas, BARBEROS);

    for (ReservaDemo r : reservas) {
      var a = asignadas.get(r.id());
      if ("CANCELADA".equals(r.estado())) {
        assertThat(a).isNull();
      } else if (a != null) {
        assertThat(a.comisionPorcentaje() != null).isEqualTo("COMPLETADA".equals(r.estado()));
      }
    }
  }

  @Test
  void es_determinista_y_sin_empleados_no_asigna() {
    List<ReservaDemo> reservas = reservas();
    assertThat(AsignadorEmpleadosDemo.asignar(reservas, BARBEROS))
        .isEqualTo(AsignadorEmpleadosDemo.asignar(reservas, BARBEROS));
    assertThat(AsignadorEmpleadosDemo.asignar(reservas, List.of())).isEmpty();
  }
}
