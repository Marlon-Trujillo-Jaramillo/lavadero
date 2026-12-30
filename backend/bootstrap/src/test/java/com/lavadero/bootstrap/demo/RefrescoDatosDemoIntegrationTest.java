package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.lavadero.messaging.ActividadReciente;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

// Contra Postgres real y conectado como el rol de la app (sujeto a RLS): el refresco crea el
// tenant del demo si falta, escribe todo, es idempotente, regenera cuando envejece y no toca a
// otros tenants.
@Testcontainers
class RefrescoDatosDemoIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  private static JdbcTemplate app;
  private static DataSourceTransactionManager transacciones;
  private static final UUID PLAN = UUID.fromString("00000000-0000-0000-0000-000000000001");

  @BeforeAll
  static void migrar() {
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration")
        .load()
        .migrate();
    var dataSource =
        new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "lavadero_app", "lavadero_app");
    app = new JdbcTemplate(dataSource);
    transacciones = new DataSourceTransactionManager(dataSource);
  }

  private static RefrescoDatosDemo refresco(Instant ahora) {
    Clock reloj = Clock.fixed(ahora, ZoneOffset.UTC);
    return new RefrescoDatosDemo(
        app,
        transacciones,
        new BCryptPasswordEncoder(4),
        reloj,
        new GeneradorDatosDemo(reloj),
        new EscritorDatosDemo(app),
        new ActividadReciente(reloj, Duration.ZERO),
        "demo",
        "demo@lavadero.app",
        "ClaveDeLaPrueba1",
        6);
  }

  private static RefrescoDatosDemo refrescoAmbos(Instant ahora) {
    Clock reloj = Clock.fixed(ahora, ZoneOffset.UTC);
    return new RefrescoDatosDemo(
        app,
        transacciones,
        new BCryptPasswordEncoder(4),
        reloj,
        new GeneradorDatosDemo(reloj),
        new EscritorDatosDemo(app),
        new ActividadReciente(reloj, Duration.ZERO),
        java.util.List.of(
            DemoDefinicion.lavadero("demo", "demo@lavadero.app", "ClaveDeLaPrueba1"),
            DemoDefinicion.barberia("demo-barberia", "demo@barberia.app", "ClaveDeLaPrueba2")),
        6);
  }

  private static Instant bogota(int dia, int hora) {
    return LocalDateTime.of(2026, 12, dia, hora, 20).toInstant(ZoneOffset.ofHours(-5));
  }

  private static <T> T comoTenant(UUID tenantId, java.util.function.Supplier<T> accion) {
    return new TransactionTemplate(transacciones)
        .execute(
            status -> {
              app.queryForObject(
                  "select set_config('app.current_tenant_id', ?, true)",
                  String.class,
                  tenantId.toString());
              return accion.get();
            });
  }

  private static long contar(UUID tenantId, String tabla) {
    return comoTenant(
        tenantId, () -> app.queryForObject("select count(*) from " + tabla, Long.class));
  }

  private static UUID tenantDemo() {
    return app.queryForObject("select id from tenant where slug = 'demo'", UUID.class);
  }

  @Test
  void creaElTenantEscribeTodoYEsIdempotenteHastaQueEnvejece() {
    assertThat(refresco(bogota(2, 10)).refrescarSiHaceFalta()).isTrue();
    UUID demo = tenantDemo();

    assertThat(contar(demo, "reserva")).isGreaterThan(300);
    assertThat(contar(demo, "servicio")).isEqualTo(9);
    assertThat(contar(demo, "insumo")).isEqualTo(8);
    assertThat(contar(demo, "gasto")).isGreaterThan(10);
    assertThat(contar(demo, "vehiculo")).isGreaterThanOrEqualTo(107);
    assertThat(contar(demo, "usuario")).isEqualTo(107 + 2); // clientes + admin + empleado
    long completadasFuturas =
        comoTenant(
            demo,
            () ->
                app.queryForObject(
                    "select count(*) from reserva where estado = 'COMPLETADA'"
                        + " and fecha_hora_inicio > ?",
                    Long.class,
                    java.sql.Timestamp.from(bogota(2, 10))));
    assertThat(completadasFuturas).isZero();

    // Misma hora: no regenera. Misma jornada pero mas de 6 h despues: si. Otro dia: si.
    long antes = contar(demo, "reserva");
    assertThat(refresco(bogota(2, 11)).refrescarSiHaceFalta()).isFalse();
    assertThat(contar(demo, "reserva")).isEqualTo(antes);
    assertThat(refresco(bogota(2, 10).plus(Duration.ofHours(7))).refrescarSiHaceFalta()).isTrue();
    assertThat(refresco(bogota(3, 10)).refrescarSiHaceFalta()).isTrue();
    assertThat(contar(demo, "usuario")).isEqualTo(107 + 2);
    assertThat(tenantDemo()).isEqualTo(demo);
  }

  @Test
  void aseguraLosDatosFiscalesAunqueNoToqueRegenerar() {
    assertThat(refresco(bogota(5, 10)).refrescarSiHaceFalta()).isTrue();
    UUID demo = tenantDemo();
    assertThat(contar(demo, "datos_fiscales")).isEqualTo(1);
    // Un demo anterior a la facturación: datos frescos pero sin datos fiscales.
    comoTenant(demo, () -> app.update("delete from datos_fiscales where tenant_id = ?", demo));

    assertThat(refresco(bogota(5, 11)).refrescarSiHaceFalta()).isFalse();

    assertThat(contar(demo, "datos_fiscales")).isEqualTo(1);
  }

  @Test
  void regeneraAunqueAlguienHayaCreadoPlanesYLecturasDeMantenimiento() {
    refresco(bogota(8, 10)).refrescarSiHaceFalta();
    UUID demo = tenantDemo();
    comoTenant(
        demo,
        () -> {
          app.update(
              "insert into plan_mantenimiento (tenant_id, servicio_id, intervalo_km, actualizado_en)"
                  + " select tenant_id, id, 5000, now() from servicio limit 1");
          return app.update(
              "insert into lectura_kilometraje"
                  + " (id, tenant_id, vehiculo_id, reserva_id, kilometraje, registrada_en)"
                  + " select gen_random_uuid(), tenant_id, vehiculo_id, id, 1000, now()"
                  + " from reserva where vehiculo_id is not null limit 1");
        });
    assertThat(contar(demo, "lectura_kilometraje")).isEqualTo(1);

    assertThat(refresco(bogota(9, 10)).refrescarSiHaceFalta()).isTrue();

    assertThat(contar(demo, "lectura_kilometraje")).isZero();
    assertThat(contar(demo, "plan_mantenimiento")).isZero();
  }

  @Test
  void noTocaLosDatosDeOtrosTenants() {
    UUID otro = UUID.randomUUID();
    app.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion)"
            + " values (?, 'Otro Lavadero', 'NIT-OTRO', 'otro-lavadero', 'ACTIVO', ?, now())",
        otro,
        PLAN);
    comoTenant(
        otro,
        () ->
            app.update(
                "insert into servicio (id, tenant_id, nombre, duracion_estimada_minutos, precio,"
                    + " moneda, activo) values (?, ?, 'Servicio ajeno', 30, 10000, 'COP', true)",
                UUID.randomUUID(),
                otro));

    refresco(bogota(2, 10)).refrescarSiHaceFalta();
    refresco(bogota(3, 10)).refrescarSiHaceFalta();

    assertThat(contar(otro, "servicio")).isEqualTo(1);
    assertThat(contar(otro, "reserva")).isZero();
    assertThat(contar(tenantDemo(), "servicio")).isEqualTo(9);
  }

  @Test
  void restableceLaClavePublicaDelAdminSiAlguienLaCambio() {
    refresco(bogota(4, 10)).refrescarSiHaceFalta();
    UUID demo = tenantDemo();
    BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(4);
    comoTenant(
        demo,
        () ->
            app.update(
                "update usuario set password_hash = ?, estado = 'INACTIVO'"
                    + " where email = 'demo@lavadero.app'",
                bcrypt.encode("OtraClaveCualquiera")));

    // Aunque los datos sigan frescos (misma hora), el admin vuelve a la clave publica.
    refresco(bogota(4, 11)).refrescarSiHaceFalta();

    Map<String, Object> admin =
        comoTenant(
            demo,
            () ->
                app.queryForMap(
                    "select password_hash, estado from usuario where email = 'demo@lavadero.app'"));
    assertThat(bcrypt.matches("ClaveDeLaPrueba1", (String) admin.get("password_hash"))).isTrue();
    assertThat(admin.get("estado")).isEqualTo("ACTIVO");
  }

  @Test
  void conElPerfilDemoExistenLosDosTenantsYElDeBarberiaEsBarberia() {
    assertThat(refrescoAmbos(bogota(6, 10)).refrescarSiHaceFalta()).isTrue();

    Map<String, Object> barberia =
        app.queryForMap("select id, nombre, vertical from tenant where slug = 'demo-barberia'");
    assertThat(barberia.get("vertical")).isEqualTo("BARBERIA");
    assertThat(barberia.get("nombre")).isEqualTo("Navaja Barber Studio");
    assertThat(app.queryForObject("select vertical from tenant where slug = 'demo'", String.class))
        .isEqualTo("LAVADERO");
    UUID id = (UUID) barberia.get("id");
    assertThat(contar(id, "servicio")).isEqualTo(8);
    assertThat(contar(id, "vehiculo")).isZero();
    assertThat(contar(id, "reserva")).isGreaterThan(100);
    assertThat(
            comoTenant(
                id,
                () ->
                    app.queryForObject(
                        "select count(*) from reserva where vehiculo_id is not null", Long.class)))
        .isZero();
    assertThat(
            comoTenant(
                id,
                () ->
                    app.queryForObject(
                        "select count(*) from usuario_rol r join usuario u on u.id = r.usuario_id"
                            + " where r.rol = 'EMPLEADO'",
                        Long.class)))
        .isEqualTo(3);
    // El lavadero sigue con sus 9 servicios y no se mezcla con el otro tenant.
    assertThat(contar(tenantDemo(), "servicio")).isEqualTo(9);
    // Base de conocimiento de cada vertical (spec 029), sin vectores hasta que VectoresDemo los
    // complete: 9 documentos y 13 fragmentos en la barbería, 9 y 16 en el lavadero.
    assertThat(contar(id, "documento_conocimiento")).isEqualTo(9);
    assertThat(contar(id, "fragmento_conocimiento")).isEqualTo(13);
    assertThat(contar(tenantDemo(), "fragmento_conocimiento")).isEqualTo(16);
    // Idempotente por tenant.
    assertThat(refrescoAmbos(bogota(6, 11)).refrescarSiHaceFalta()).isFalse();
  }

  @Test
  void sinVisitasSoloVaALaBaseCuandoLosDatosVencen() {
    AtomicInteger consultas = new AtomicInteger();
    var contadas =
        new DataSourceTransactionManager(app.getDataSource()) {
          @Override
          protected void doBegin(Object transaccion, TransactionDefinition d) {
            consultas.incrementAndGet();
            super.doBegin(transaccion, d);
          }
        };
    Clock reloj = mock(Clock.class);
    when(reloj.instant()).thenReturn(bogota(7, 9));
    ActividadReciente actividad = new ActividadReciente(reloj, Duration.ofMinutes(5));
    RefrescoDatosDemo refresco =
        new RefrescoDatosDemo(
            app,
            contadas,
            new BCryptPasswordEncoder(4),
            reloj,
            new GeneradorDatosDemo(reloj),
            new EscritorDatosDemo(app),
            actividad,
            "demo",
            "demo@lavadero.app",
            "ClaveDeLaPrueba1",
            6);

    when(reloj.instant()).thenReturn(bogota(7, 10));
    refresco.revisar();
    assertThat(consultas).hasValue(1); // primera revision: siempre

    when(reloj.instant()).thenReturn(bogota(7, 11));
    refresco.revisar();
    assertThat(consultas).hasValue(1); // vigentes y sin visitas: no consulta

    actividad.registrar();
    refresco.revisar();
    assertThat(consultas).hasValue(2); // hubo una visita: revisa (clave publica, datos fiscales)

    when(reloj.instant()).thenReturn(bogota(7, 17));
    refresco.revisar();
    assertThat(consultas).hasValue(3); // vencidos (mas de 6 h): regenera aunque no haya visitas
  }
}
