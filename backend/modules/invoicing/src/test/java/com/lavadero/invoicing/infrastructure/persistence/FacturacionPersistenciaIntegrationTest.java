package com.lavadero.invoicing.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.repository.DatosFiscalesRepository;
import com.lavadero.shared.security.TenantContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Contra PostgreSQL real con el rol de la app (sin superusuario): RLS aísla los datos fiscales de
 * cada lavadero, y el bloqueo de fila impide que dos facturas simultáneas tomen el mismo número.
 */
@SpringBootTest(classes = InvoicingTestApplication.class)
@Testcontainers
class FacturacionPersistenciaIntegrationTest {

  private static final UUID PLAN_STARTER = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  @DynamicPropertySource
  static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRES::getUsername);
    registry.add("spring.flyway.password", POSTGRES::getPassword);
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", () -> "lavadero_app");
    registry.add("spring.datasource.password", () -> "lavadero_app");
  }

  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transacciones;
  @Autowired private DatosFiscalesRepository repository;

  @Test
  void cadaLavaderoSoloVeSusPropiosDatosFiscales() {
    UUID a = crearTenant();
    UUID b = crearTenant();
    comoTenant(a, () -> repository.save(datos(a, "900111111-1")));
    comoTenant(b, () -> repository.save(datos(b, "900222222-2")));

    assertThat(comoTenant(a, () -> repository.delTenantActual().orElseThrow().getNit()))
        .isEqualTo("900111111-1");
    assertThat(
            comoTenant(
                a, () -> jdbc.queryForObject("select count(*) from datos_fiscales", Integer.class)))
        .isEqualTo(1);
  }

  @Test
  void ochoFacturasSimultaneasNuncaRepitenNumero() throws Exception {
    UUID tenant = crearTenant();
    comoTenant(tenant, () -> repository.save(datos(tenant, "900333333-3")));

    Callable<Long> tomar =
        () ->
            comoTenant(
                tenant,
                () -> {
                  DatosFiscales d = repository.delTenantActualParaActualizar().orElseThrow();
                  long numero = d.tomarNumero(AHORA);
                  repository.save(d);
                  return numero;
                });
    ExecutorService hilos = Executors.newFixedThreadPool(8);
    List<Future<Long>> resultados = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      resultados.add(hilos.submit(tomar));
    }
    List<Long> numeros = new ArrayList<>();
    for (Future<Long> r : resultados) {
      numeros.add(r.get());
    }
    hilos.shutdown();

    assertThat(numeros).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
  }

  @Test
  void laFacturaSoloApuntaASucursalesYReservasDeSuMismoLavadero() {
    // Cada FK de factura hacia sucursal o reserva incluye tenant_id (V31).
    List<String> fks =
        jdbc.queryForList(
            "select c.conname || ':' || string_agg(a.attname, ',' order by a.attname)"
                + " from pg_constraint c"
                + " join pg_attribute a on a.attrelid = c.conrelid and a.attnum = any (c.conkey)"
                + " where c.conrelid = 'factura'::regclass and c.contype = 'f'"
                + " and c.confrelid in ('sucursal'::regclass, 'reserva'::regclass)"
                + " group by c.conname",
            String.class);
    assertThat(fks)
        .containsExactlyInAnyOrder(
            "fk_factura_sucursal_mismo_tenant:sucursal_id,tenant_id",
            "fk_factura_reserva_mismo_tenant:reserva_id,tenant_id");
  }

  @Test
  void lasDosTablasTienenRlsActivadaYForzada() {
    List<String> sinRls =
        jdbc.queryForList(
            "select relname from pg_class where relname in ('datos_fiscales', 'factura')"
                + " and not (relrowsecurity and relforcerowsecurity)",
            String.class);
    assertThat(sinRls).isEmpty();
  }

  private <T> T comoTenant(UUID tenantId, Supplier<T> accion) {
    TenantContext.set(tenantId);
    try {
      return new TransactionTemplate(transacciones)
          .execute(
              estado -> {
                jdbc.queryForObject(
                    "select set_config('app.current_tenant_id', ?, true)",
                    String.class,
                    tenantId.toString());
                return accion.get();
              });
    } finally {
      TenantContext.clear();
    }
  }

  private UUID crearTenant() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion) "
            + "values (?, ?, ?, ?, 'ACTIVO', ?, now())",
        id,
        "Lavadero " + id,
        "NIT-" + id,
        "slug-" + id.toString().substring(0, 8),
        PLAN_STARTER);
    return id;
  }

  private static DatosFiscales datos(UUID tenant, String nit) {
    return DatosFiscales.configurar(
        tenant,
        nit,
        "Lavadero S.A.S.",
        "18760000001",
        "SETT",
        1,
        100,
        new BigDecimal("19"),
        null,
        0,
        AHORA);
  }
}
