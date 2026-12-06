package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.bootstrap.demo.DatosDemo.ClienteDemo;
import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.MovimientoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.PerfilCliente;
import com.lavadero.bootstrap.demo.DatosDemo.ReservaDemo;
import com.lavadero.scheduling.domain.model.crm.SegmentoCliente;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GeneradorDatosDemoTest {

  private static final ContextoDemo CTX =
      new ContextoDemo(UUID.randomUUID(), UUID.randomUUID(), 2, UUID.randomUUID(), "COP");

  // Miercoles 2026-12-02, a la hora de Bogota indicada (UTC-5).
  private static Instant bogota(int dia, int hora, int minuto) {
    return LocalDateTime.of(2026, 12, dia, hora, minuto).toInstant(ZoneOffset.ofHours(-5));
  }

  private static DatosDemo generar(Instant ahora) {
    return new GeneradorDatosDemo(Clock.fixed(ahora, ZoneOffset.UTC)).generar(CTX);
  }

  private static LocalDate dia(Instant instante) {
    return instante.atZone(GeneradorDatosDemo.ZONA).toLocalDate();
  }

  private static List<ReservaDemo> con(DatosDemo datos, String estado) {
    return datos.reservas().stream().filter(r -> r.estado().equals(estado)).toList();
  }

  private static final List<Instant> RELOJES =
      List.of(
          bogota(2, 10, 20),
          bogota(2, 6, 0),
          bogota(2, 8, 5),
          bogota(2, 14, 45),
          bogota(2, 17, 55),
          bogota(2, 21, 30),
          bogota(6, 11, 0),
          bogota(7, 10, 0),
          bogota(31, 12, 0));

  @Test
  void nuncaHayCompletadasNiEnProgresoEnElFuturo() {
    for (Instant ahora : RELOJES) {
      DatosDemo datos = generar(ahora);
      for (ReservaDemo r : datos.reservas()) {
        if (r.estado().equals("COMPLETADA")) {
          assertThat(r.fin()).isBeforeOrEqualTo(ahora);
        }
        if (r.estado().equals("EN_PROGRESO")) {
          assertThat(r.inicio()).isBeforeOrEqualTo(ahora);
          assertThat(r.fin()).isAfter(ahora);
        }
        if (r.estado().equals("PENDIENTE")) {
          assertThat(r.inicio()).isAfterOrEqualTo(ahora);
        }
      }
    }
  }

  @Test
  void laAgendaDeHoyMezclaCompletadasEnProcesoYPendientes() {
    Instant ahora = bogota(2, 10, 20);
    DatosDemo datos = generar(ahora);
    List<ReservaDemo> hoy =
        datos.reservas().stream().filter(r -> dia(r.inicio()).equals(datos.hoy())).toList();

    assertThat(datos.hoy()).isEqualTo(LocalDate.of(2026, 12, 2));
    assertThat(hoy).extracting(ReservaDemo::estado).contains("COMPLETADA", "EN_PROGRESO");
    assertThat(hoy).extracting(ReservaDemo::estado).contains("PENDIENTE");
    assertThat(hoy.stream().filter(r -> r.estado().equals("PENDIENTE")).count()).isBetween(1L, 5L);
  }

  @Test
  void antesDeAbrirTodoHoyEstaPendienteYDespuesDeCerrarTodoCompletado() {
    DatosDemo temprano = generar(bogota(2, 6, 0));
    DatosDemo tarde = generar(bogota(2, 21, 30));
    for (ReservaDemo r : temprano.reservas()) {
      if (dia(r.inicio()).equals(temprano.hoy())) {
        assertThat(r.estado()).isEqualTo("PENDIENTE");
      }
    }
    for (ReservaDemo r : tarde.reservas()) {
      if (dia(r.inicio()).equals(tarde.hoy())) {
        assertThat(r.estado()).isEqualTo("COMPLETADA");
      }
    }
    assertThat(temprano.reservas().stream().filter(r -> dia(r.inicio()).equals(temprano.hoy())))
        .isNotEmpty();
    assertThat(tarde.reservas().stream().filter(r -> dia(r.inicio()).equals(tarde.hoy())))
        .isNotEmpty();
  }

  @Test
  void hayPendientesEnLosProximosDias() {
    Instant ahora = bogota(2, 10, 20);
    DatosDemo datos = generar(ahora);
    LocalDate hoy = datos.hoy();
    Set<LocalDate> diasConPendientes =
        con(datos, "PENDIENTE").stream()
            .map(r -> dia(r.inicio()))
            .filter(d -> d.isAfter(hoy))
            .collect(Collectors.toSet());
    assertThat(diasConPendientes).hasSizeGreaterThanOrEqualTo(3);
    assertThat(diasConPendientes).allMatch(d -> !d.isAfter(hoy.plusDays(5)));
  }

  @Test
  void elHistorialCubreOchoSemanasSoloHaciaAtras() {
    DatosDemo datos = generar(bogota(2, 10, 20));
    List<ReservaDemo> completadas = con(datos, "COMPLETADA");
    LocalDate primera =
        completadas.stream().map(r -> dia(r.inicio())).min(LocalDate::compareTo).get();

    assertThat(completadas.size()).isGreaterThanOrEqualTo(300);
    assertThat(primera).isBeforeOrEqualTo(datos.hoy().minusDays(50));
    assertThat(primera).isAfterOrEqualTo(datos.hoy().minusDays(GeneradorDatosDemo.DIAS_HISTORIAL));
    assertThat(con(datos, "CANCELADA")).isNotEmpty();
  }

  @Test
  void elHistorialSeDesplazaConLaFecha() {
    DatosDemo a = generar(bogota(2, 10, 20));
    DatosDemo b = generar(bogota(9, 10, 20));
    assertThat(b.hoy()).isEqualTo(a.hoy().plusDays(7));
    for (ReservaDemo r : con(b, "COMPLETADA")) {
      assertThat(r.fin()).isBeforeOrEqualTo(bogota(9, 10, 20));
    }
    assertThat(con(b, "COMPLETADA").stream().filter(r -> dia(r.inicio()).equals(b.hoy())))
        .isNotEmpty();
  }

  @Test
  void esDeterministaParaElMismoMomento() {
    assertThat(generar(bogota(2, 10, 20))).isEqualTo(generar(bogota(2, 10, 20)));
  }

  @Test
  void ningunaHoraSuperaLaCapacidadDeLaSucursal() {
    for (Instant ahora : RELOJES) {
      List<ReservaDemo> activas =
          generar(ahora).reservas().stream().filter(r -> !r.estado().equals("CANCELADA")).toList();
      for (ReservaDemo r : activas) {
        long simultaneas =
            activas.stream()
                .filter(o -> !o.inicio().isAfter(r.inicio()) && o.fin().isAfter(r.inicio()))
                .count();
        assertThat(simultaneas).isLessThanOrEqualTo(CTX.capacidad());
      }
    }
  }

  @Test
  void elCrmTieneTodosLosSegmentos() {
    Instant ahora = bogota(2, 10, 20);
    DatosDemo datos = generar(ahora);
    Map<UUID, List<ReservaDemo>> porCliente = new HashMap<>();
    for (ReservaDemo r : datos.reservas()) {
      porCliente.computeIfAbsent(r.clienteId(), k -> new ArrayList<>()).add(r);
    }
    Set<SegmentoCliente> segmentos = EnumSet.noneOf(SegmentoCliente.class);
    for (ClienteDemo cliente : datos.clientes()) {
      segmentos.add(segmento(porCliente.getOrDefault(cliente.id(), List.of()), ahora));
    }
    assertThat(segmentos).containsExactlyInAnyOrder(SegmentoCliente.values());
  }

  // Misma regla que ClienteCrmRepositoryAdapter, en memoria.
  private static SegmentoCliente segmento(List<ReservaDemo> reservas, Instant ahora) {
    List<Instant> visitas =
        reservas.stream()
            .filter(r -> r.estado().equals("COMPLETADA"))
            .map(ReservaDemo::inicio)
            .sorted()
            .toList();
    if (visitas.isEmpty()) {
      return SegmentoCliente.SIN_VISITAS;
    }
    Instant primera = visitas.get(0);
    Instant ultima = visitas.get(visitas.size() - 1);
    boolean tieneProxima =
        reservas.stream()
            .anyMatch(r -> r.estado().equals("PENDIENTE") && !r.inicio().isBefore(ahora));
    int n = visitas.size();
    Duration ritmo = n > 1 ? Duration.between(primera, ultima).dividedBy(n - 1) : Duration.ZERO;
    Duration umbral =
        n == 1
            ? Duration.ofDays(SegmentoCliente.DIAS_RIESGO_UNA_VISITA)
            : max(Duration.ofDays(SegmentoCliente.DIAS_MINIMOS_RIESGO), ritmo.multipliedBy(2));
    if (!tieneProxima && ultima.isBefore(ahora.minus(umbral))) {
      return SegmentoCliente.EN_RIESGO;
    }
    boolean primeraReciente =
        !primera.isBefore(ahora.minus(Duration.ofDays(SegmentoCliente.DIAS_VENTANA_NUEVO)));
    if (primeraReciente && n < SegmentoCliente.VISITAS_FRECUENTE) {
      return SegmentoCliente.NUEVO;
    }
    if (n >= SegmentoCliente.VISITAS_FRECUENTE
        && ritmo.compareTo(Duration.ofDays(SegmentoCliente.DIAS_INTERVALO_FRECUENTE)) <= 0) {
      return SegmentoCliente.FRECUENTE;
    }
    return SegmentoCliente.OCASIONAL;
  }

  private static Duration max(Duration a, Duration b) {
    return a.compareTo(b) >= 0 ? a : b;
  }

  @Test
  void elInventarioEsCoherenteYHayInsumosPorReponer() {
    DatosDemo datos = generar(bogota(2, 10, 20));
    Map<UUID, List<MovimientoDemo>> porInsumo =
        datos.movimientos().stream()
            .sorted((a, b) -> a.creadoEn().compareTo(b.creadoEn()))
            .collect(Collectors.groupingBy(MovimientoDemo::insumoId));

    long porReponer = 0;
    for (var insumo : datos.insumos()) {
      BigDecimal saldo = BigDecimal.ZERO;
      for (MovimientoDemo m : porInsumo.get(insumo.id())) {
        saldo = saldo.add(m.cantidad());
        assertThat(m.saldo()).isEqualByComparingTo(saldo);
        assertThat(saldo.signum()).isGreaterThanOrEqualTo(0);
        assertThat(m.creadoEn()).isBeforeOrEqualTo(datos.generadoEn());
      }
      assertThat(insumo.cantidad()).isEqualByComparingTo(saldo);
      if (insumo.cantidad().compareTo(insumo.minimo()) < 0) {
        porReponer++;
      }
    }
    assertThat(porReponer).isGreaterThanOrEqualTo(1);

    long completadas = con(datos, "COMPLETADA").size();
    long consumos = datos.movimientos().stream().filter(m -> m.tipo().equals("CONSUMO")).count();
    assertThat(consumos).isGreaterThanOrEqualTo(completadas);
    Set<String> unicos = new HashSet<>();
    datos.movimientos().stream()
        .filter(m -> m.tipo().equals("CONSUMO"))
        .forEach(m -> assertThat(unicos.add(m.reservaId() + "/" + m.insumoId())).isTrue());
  }

  @Test
  void losGastosSonCoherentesConLosIngresos() {
    DatosDemo datos = generar(bogota(2, 10, 20));
    BigDecimal ingresos =
        con(datos, "COMPLETADA").stream()
            .map(ReservaDemo::precio)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal gastos =
        datos.gastos().stream().map(g -> g.monto()).reduce(BigDecimal.ZERO, BigDecimal::add);

    assertThat(datos.gastos())
        .allSatisfy(
            g -> {
              assertThat(g.monto().signum()).isPositive();
              assertThat(g.fecha()).isBeforeOrEqualTo(datos.hoy());
              assertThat(g.descripcion().length()).isLessThanOrEqualTo(120);
            });
    assertThat(datos.gastos())
        .extracting(g -> g.categoria())
        .contains("ARRIENDO", "NOMINA", "INSUMOS", "SERVICIOS_PUBLICOS", "MANTENIMIENTO");
    assertThat(gastos).isLessThan(ingresos.multiply(new BigDecimal("0.95")));
    assertThat(gastos).isGreaterThan(ingresos.multiply(new BigDecimal("0.4")));
  }

  @Test
  void clientesYPlacasSonInventadosYValidos() {
    DatosDemo datos = generar(bogota(2, 10, 20));
    assertThat(datos.clientes())
        .extracting(ClienteDemo::email)
        .doesNotHaveDuplicates()
        .allMatch(e -> e.endsWith("@example.com"));
    assertThat(datos.clientes()).extracting(ClienteDemo::nombre).doesNotHaveDuplicates();
    assertThat(datos.vehiculos())
        .extracting(v -> v.placa())
        .doesNotHaveDuplicates()
        .allMatch(p -> p.matches("^[A-Z]{3}\\d{2}[A-Z0-9]$"));
    assertThat(datos.clientes())
        .extracting(ClienteDemo::perfil)
        .containsAll(EnumSet.allOf(PerfilCliente.class));
    assertThat(datos.reservas()).allSatisfy(r -> assertThat(r.placa()).isNotBlank());
  }

  @Test
  void elCuponSoloSeAplicaConDescuentoYConteoCorrecto() {
    DatosDemo datos = generar(bogota(2, 10, 20));
    List<ReservaDemo> conCupon =
        datos.reservas().stream().filter(r -> r.promocionId() != null).toList();
    assertThat(conCupon).isNotEmpty();
    assertThat(conCupon)
        .allSatisfy(
            r -> {
              assertThat(r.precioLista()).isNotNull();
              assertThat(r.precio()).isLessThan(r.precioLista());
            });
    assertThat(datos.promociones().get(0).usos()).isEqualTo(conCupon.size());
  }

  private static DatosDemo generarBarberia(Instant ahora) {
    return new GeneradorDatosDemo(Clock.fixed(ahora, ZoneOffset.UTC))
        .generar(CTX, CatalogoDemo.BARBERIA);
  }

  @Test
  void elCatalogoBarberiaNoCreaVehiculosNiChecklist() {
    DatosDemo datos = generarBarberia(bogota(2, 10, 20));

    assertThat(datos.vehiculos()).isEmpty();
    assertThat(datos.checklist()).isEmpty();
    assertThat(datos.reservas()).hasSizeGreaterThan(100);
    assertThat(datos.reservas())
        .allSatisfy(
            r -> {
              assertThat(r.vehiculoId()).isNull();
              assertThat(r.placa()).isNull();
            });
  }

  @Test
  void elCatalogoBarberiaTieneLosServiciosDelSpecYLasReservasLosUsan() {
    DatosDemo datos = generarBarberia(bogota(2, 10, 20));

    assertThat(datos.servicios())
        .extracting(s -> s.nombre() + "|" + s.precio().intValue() + "|" + s.minutos())
        .containsExactly(
            "Corte clásico|25000|30",
            "Fade|30000|40",
            "Corte + barba|40000|50",
            "Perfilado de barba|18000|20",
            "Diseño / líneas|15000|20",
            "Afeitado con toalla caliente|28000|35",
            "Corte niño|20000|25",
            "Cejas|8000|10");
    Set<UUID> ids = datos.servicios().stream().map(s -> s.id()).collect(Collectors.toSet());
    assertThat(datos.reservas()).allSatisfy(r -> assertThat(ids).contains(r.servicioId()));
    assertThat(datos.recetas()).allSatisfy(r -> assertThat(ids).contains(r.servicioId()));
    assertThat(datos.incidencias()).extracting(i -> i.categoria()).doesNotContain("DANIO_VEHICULO");
    assertThat(datos.insumos()).allSatisfy(i -> assertThat(i.cantidad()).isNotNegative());
  }

  @Test
  void elCatalogoBarberiaEsDeterminista() {
    assertThat(generarBarberia(bogota(2, 10, 20))).isEqualTo(generarBarberia(bogota(2, 10, 20)));
  }

  @Test
  void generarSinCatalogoEsElDelLavadero() {
    Instant ahora = bogota(2, 10, 20);
    assertThat(generar(ahora))
        .isEqualTo(
            new GeneradorDatosDemo(Clock.fixed(ahora, ZoneOffset.UTC))
                .generar(CTX, CatalogoDemo.LAVADERO));
  }
}
