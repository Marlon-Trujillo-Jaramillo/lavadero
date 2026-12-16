package com.lavadero.scheduling.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.scheduling.SchedulingTestApplication;
import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import com.lavadero.scheduling.domain.model.mantenimiento.UltimoServicioVehiculo;
import com.lavadero.scheduling.domain.repository.HistorialMantenimientoRepository;
import com.lavadero.scheduling.domain.repository.LecturaKilometrajeRepository;
import com.lavadero.scheduling.domain.repository.PlanMantenimientoRepository;
import com.lavadero.shared.security.TenantContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Mantenimiento preventivo (spec 032) contra Postgres real con el rol no-superusuario
 * `lavadero_app`: RLS de `plan_mantenimiento` y `lectura_kilometraje`, y el modelo de lectura del
 * semáforo (última reserva completada por vehículo y servicio, con su kilometraje).
 */
@SpringBootTest(classes = SchedulingTestApplication.class)
@Testcontainers
class MantenimientoIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  @DynamicPropertySource
  static void datasourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRES::getUsername);
    registry.add("spring.flyway.password", POSTGRES::getPassword);

    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", () -> "lavadero_app");
    registry.add("spring.datasource.password", () -> "lavadero_app");
  }

  @Autowired private PlanMantenimientoRepository planRepository;
  @Autowired private LecturaKilometrajeRepository lecturaRepository;
  @Autowired private HistorialMantenimientoRepository historialRepository;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PlatformTransactionManager transactionManager;

  private RlsTestFixtures fixtures;

  @AfterEach
  void limpiarTenant() {
    TenantContext.clear();
  }

  @Test
  void cadaTenantVeSoloSusPlanesLecturasEHistorial() {
    fixtures = new RlsTestFixtures(jdbcTemplate, transactionManager);
    Negocio a = negocio("Lavadero A", "AAA111", 10_000);
    Negocio b = negocio("Lavadero B", "BBB222", 50_000);

    List<PlanMantenimiento> planesA = comoTenant(a.tenant, planRepository::listar);
    assertThat(planesA).extracting(PlanMantenimiento::servicioId).containsExactly(a.servicio);

    List<LecturaKilometraje> lecturasDeAmbos =
        comoTenant(a.tenant, () -> lecturaRepository.deVehiculos(List.of(a.vehiculo, b.vehiculo)));
    assertThat(lecturasDeAmbos).extracting(LecturaKilometraje::vehiculoId).containsOnly(a.vehiculo);

    List<UltimoServicioVehiculo> historialA =
        comoTenant(a.tenant, () -> historialRepository.ultimosServiciosConPlan(null));
    assertThat(historialA).hasSize(1);
    assertThat(historialA.getFirst().placa()).isEqualTo("AAA111");
    assertThat(historialA.getFirst().ultimo().kilometraje()).isEqualTo(10_000);

    assertThat(comoTenant(b.tenant, () -> lecturaRepository.ultimoKilometraje(a.vehiculo)))
        .isEmpty();
    assertThat(comoTenant(b.tenant, () -> lecturaRepository.ultimoKilometraje(b.vehiculo)))
        .contains(50_000);
  }

  @Test
  void elPlanSeReemplazaSinDuplicarse() {
    fixtures = new RlsTestFixtures(jdbcTemplate, transactionManager);
    Negocio a = negocio("Lavadero C", "CCC333", 1_000);

    comoTenant(
        a.tenant,
        () ->
            planRepository.guardar(
                new PlanMantenimiento(a.tenant, a.servicio, null, 90), Instant.now()));

    assertThat(comoTenant(a.tenant, planRepository::listar))
        .singleElement()
        .satisfies(
            p -> {
              assertThat(p.intervaloKm()).isNull();
              assertThat(p.intervaloDias()).isEqualTo(90);
            });
  }

  private record Negocio(UUID tenant, UUID servicio, UUID vehiculo) {}

  /** Tenant con un servicio con plan, un vehículo y una reserva completada con su kilometraje. */
  private Negocio negocio(String nombre, String placa, int km) {
    UUID tenant = fixtures.crearTenant(nombre);
    UUID sucursal = fixtures.crearSucursal(tenant);
    UUID servicio = fixtures.crearServicio(tenant, "Cambio de aceite");
    UUID cliente = fixtures.crearUsuario(tenant);
    UUID vehiculo = UUID.randomUUID();
    UUID reserva = fixtures.crearReserva(tenant, sucursal, servicio, cliente);
    comoTenant(
        tenant,
        () -> {
          jdbcTemplate.update(
              "insert into vehiculo (id, tenant_id, cliente_id, placa, tipo, activo, creado_en) "
                  + "values (?, ?, ?, ?, 'AUTOMOVIL', true, now())",
              vehiculo,
              tenant,
              cliente,
              placa);
          jdbcTemplate.update(
              "update reserva set estado = 'COMPLETADA', vehiculo_id = ?, vehiculo_placa = ? "
                  + "where id = ?",
              vehiculo,
              placa,
              reserva);
          planRepository.guardar(
              new PlanMantenimiento(tenant, servicio, 5_000, 180), Instant.now());
          lecturaRepository.guardar(
              new LecturaKilometraje(
                  UUID.randomUUID(),
                  tenant,
                  vehiculo,
                  reserva,
                  km,
                  Timestamp.valueOf("2026-08-01 10:30:00").toInstant()));
          return null;
        });
    return new Negocio(tenant, servicio, vehiculo);
  }

  private <T> T comoTenant(UUID tenant, Supplier<T> accion) {
    TenantContext.set(tenant);
    try {
      return fixtures.comoTenant(tenant, accion);
    } finally {
      TenantContext.clear();
    }
  }
}
