package com.lavadero.scheduling.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.scheduling.SchedulingTestApplication;
import com.lavadero.scheduling.domain.model.ComisionAgregada;
import com.lavadero.scheduling.domain.model.EmpleadoDeAgenda;
import com.lavadero.scheduling.domain.model.PorcentajeComision;
import com.lavadero.scheduling.domain.model.Reserva;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import com.lavadero.scheduling.domain.repository.ReservaRepository;
import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Spec 022 contra Postgres real: el empleado y la comisión congelada se guardan y se leen, la FK
 * compuesta impide un empleado de otro lavadero, el puerto de empleados respeta rol, estado,
 * sucursal y RLS, y el reporte de comisiones suma bien.
 */
@SpringBootTest(classes = SchedulingTestApplication.class)
@Testcontainers
class EmpleadoReservaIntegrationTest {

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

  private static final Instant HOY = Instant.parse("2026-08-01T15:00:00Z");

  @Autowired private ReservaRepository reservaRepository;
  @Autowired private EmpleadoAgendaRepository empleadoRepository;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PlatformTransactionManager transactionManager;

  @Test
  void guardaYLeeElEmpleadoYLaComisionCongelada() {
    var f = new RlsTestFixtures(jdbcTemplate, transactionManager);
    UUID tenant = f.crearTenant("Barbería A");
    UUID sucursal = f.crearSucursal(tenant);
    UUID servicio = f.crearServicio(tenant, "Fade");
    UUID cliente = f.crearUsuario(tenant);
    UUID barbero = crearEmpleado(f, tenant, sucursal, "Andrés", "50", "ACTIVO");

    Reserva reserva = nueva(tenant, sucursal, servicio, cliente, "30000");
    reserva.asignarEmpleado(barbero);
    reserva.iniciar();
    reserva.completar(PorcentajeComision.de(new BigDecimal("50")));
    f.comoTenant(tenant, () -> reservaRepository.save(reserva));

    Reserva leida = f.comoTenant(tenant, () -> reservaRepository.findById(reserva.getId())).get();
    assertThat(leida.getEmpleadoId()).contains(barbero);
    assertThat(leida.getComisionMonto()).contains(Money.cop(new BigDecimal("15000")));
  }

  @Test
  void laBaseRechazaUnEmpleadoDeOtroLavadero() {
    var f = new RlsTestFixtures(jdbcTemplate, transactionManager);
    UUID tenantA = f.crearTenant("Barbería A");
    UUID tenantB = f.crearTenant("Barbería B");
    UUID sucursalA = f.crearSucursal(tenantA);
    UUID sucursalB = f.crearSucursal(tenantB);
    UUID servicio = f.crearServicio(tenantA, "Corte");
    UUID cliente = f.crearUsuario(tenantA);
    UUID barberoDeB = crearEmpleado(f, tenantB, sucursalB, "Intruso", "50", "ACTIVO");

    Reserva reserva = nueva(tenantA, sucursalA, servicio, cliente, "25000");
    reserva.asignarEmpleado(barberoDeB);

    assertThatThrownBy(() -> f.comoTenant(tenantA, () -> reservaRepository.save(reserva)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void elPuertoDeEmpleadosRespetaRolEstadoSucursalYTenant() {
    var f = new RlsTestFixtures(jdbcTemplate, transactionManager);
    UUID tenant = f.crearTenant("Barbería A");
    UUID otroTenant = f.crearTenant("Barbería B");
    UUID norte = f.crearSucursal(tenant);
    UUID sur = f.crearSucursal(tenant);
    UUID andres = crearEmpleado(f, tenant, norte, "Andrés", "50", "ACTIVO");
    UUID bruno = crearEmpleado(f, tenant, norte, "Bruno", "40", "ACTIVO");
    crearEmpleado(f, tenant, norte, "Inactivo", "40", "BLOQUEADO");
    crearEmpleado(f, tenant, sur, "Del sur", "40", "ACTIVO");
    UUID cliente = f.crearUsuario(tenant);
    UUID ajeno = crearEmpleado(f, otroTenant, f.crearSucursal(otroTenant), "Ajeno", "40", "ACTIVO");

    List<EmpleadoDeAgenda> delNorte =
        f.comoTenant(tenant, () -> empleadoRepository.listarActivosDeSucursal(norte));
    assertThat(delNorte).extracting(EmpleadoDeAgenda::id).containsExactly(andres, bruno);

    assertThat(f.comoTenant(tenant, () -> empleadoRepository.buscarActivo(cliente))).isEmpty();
    assertThat(f.comoTenant(tenant, () -> empleadoRepository.buscarActivo(ajeno))).isEmpty();
    assertThat(f.comoTenant(tenant, () -> empleadoRepository.porcentajeDe(bruno)))
        .contains(PorcentajeComision.de(new BigDecimal("40")));
  }

  @Test
  void elReporteSumaPorEmpleadoConPromocionYSinCanceladas() {
    var f = new RlsTestFixtures(jdbcTemplate, transactionManager);
    UUID tenant = f.crearTenant("Barbería A");
    UUID sucursal = f.crearSucursal(tenant);
    UUID servicio = f.crearServicio(tenant, "Corte");
    UUID cliente = f.crearUsuario(tenant);
    UUID andres = crearEmpleado(f, tenant, sucursal, "Andrés", "50", "ACTIVO");
    UUID bruno = crearEmpleado(f, tenant, sucursal, "Bruno", "45.5", "ACTIVO");

    completar(f, nueva(tenant, sucursal, servicio, cliente, "30000"), andres, "50");
    // Comisión sobre lo cobrado (con una promoción, el precio guardado ya es el final).
    completar(f, nueva(tenant, sucursal, servicio, cliente, "27500"), bruno, "45.5");
    completar(f, nueva(tenant, sucursal, servicio, cliente, "20000"), null, null);
    Reserva cancelada = nueva(tenant, sucursal, servicio, cliente, "99000");
    cancelada.asignarEmpleado(andres);
    cancelada.cancelar();
    f.comoTenant(tenant, () -> reservaRepository.save(cancelada));

    Map<UUID, ComisionAgregada> porEmpleado =
        f
            .comoTenant(
                tenant,
                () ->
                    reservaRepository.obtenerComisiones(
                        HOY.minusSeconds(3600), HOY.plusSeconds(3600), null))
            .stream()
            .collect(
                Collectors.toMap(
                    a -> a.empleadoId() == null ? new UUID(0, 0) : a.empleadoId(),
                    Function.identity()));

    assertThat(porEmpleado.get(andres).servicios()).isEqualTo(1);
    assertThat(porEmpleado.get(andres).comision().monto()).isEqualByComparingTo("15000");
    // 27500 × 45.5 % = 12512.5 → 12513
    assertThat(porEmpleado.get(bruno).ventas().monto()).isEqualByComparingTo("27500");
    assertThat(porEmpleado.get(bruno).comision().monto()).isEqualByComparingTo("12513");
    assertThat(porEmpleado.get(new UUID(0, 0)).ventas().monto()).isEqualByComparingTo("20000");
    assertThat(porEmpleado.get(new UUID(0, 0)).comision().monto()).isEqualByComparingTo("0");
  }

  private void completar(RlsTestFixtures f, Reserva reserva, UUID empleado, String porcentaje) {
    if (empleado != null) {
      reserva.asignarEmpleado(empleado);
    }
    reserva.iniciar();
    reserva.completar(
        porcentaje == null ? null : PorcentajeComision.de(new BigDecimal(porcentaje)));
    f.comoTenant(reserva.getTenantId(), () -> reservaRepository.save(reserva));
  }

  private static Reserva nueva(
      UUID tenant, UUID sucursal, UUID servicio, UUID cliente, String precio) {
    return Reserva.nueva(
        tenant, sucursal, servicio, cliente, HOY, 30, Money.cop(new BigDecimal(precio)));
  }

  private UUID crearEmpleado(
      RlsTestFixtures f,
      UUID tenant,
      UUID sucursal,
      String nombre,
      String porcentaje,
      String estado) {
    UUID id = UUID.randomUUID();
    f.comoTenant(
        tenant,
        () -> {
          jdbcTemplate.update(
              "insert into usuario (id, tenant_id, email, nombre, password_hash, estado,"
                  + " sucursal_id, comision_porcentaje) values (?, ?, ?, ?, 'hash', ?, ?, ?)",
              id,
              tenant,
              "empleado-" + id + "@example.com",
              nombre,
              estado,
              sucursal,
              new BigDecimal(porcentaje));
          return jdbcTemplate.update(
              "insert into usuario_rol (usuario_id, rol) values (?, 'EMPLEADO')", id);
        });
    return id;
  }
}
