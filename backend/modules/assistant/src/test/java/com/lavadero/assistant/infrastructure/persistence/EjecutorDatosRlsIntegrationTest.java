package com.lavadero.assistant.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.assistant.application.dto.ResultadoConsulta;
import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import com.lavadero.assistant.infrastructure.persistence.SemillaDatosNegocio.Semilla;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Supplier;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Capas 3 a 5 de la spec 030 SIN el validador: el SQL llega tal cual, como si el modelo hubiera
 * escrito un ataque y el validador tuviera un hueco. Flyway corre como superusuario y el ejecutor
 * como {@code lavadero_app} (con un solo usuario la RLS no se probaría, ver rls-guardian). Una sola
 * conexión: así se comprueba también que después de cada consulta la conexión vuelve sin el rol
 * lector ni el alcance.
 */
@Testcontainers
class EjecutorDatosRlsIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  private static JdbcTemplate app;
  private static DataSourceTransactionManager transacciones;
  private static EjecutorConsultasDatosJdbc ejecutor;
  private static Semilla semilla;

  @BeforeAll
  static void migrarYSembrar() {
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration")
        .load()
        .migrate();
    semilla =
        SemillaDatosNegocio.sembrar(
            new JdbcTemplate(
                new SingleConnectionDataSource(
                    POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), true)));
    var dataSource =
        new SingleConnectionDataSource(POSTGRES.getJdbcUrl(), "lavadero_app", "lavadero_app", true);
    app = new JdbcTemplate(dataSource);
    transacciones = new DataSourceTransactionManager(dataSource);
    ejecutor = new EjecutorConsultasDatosJdbc(app);
  }

  @Test
  void cadaColumnaDiceSuTipoParaQueLaPantallaSepaQueEsDinero() {
    ResultadoConsulta r =
        comoBarberia(
            () ->
                ejecutor.ejecutar(
                    "select servicio, count(*) as ventas, sum(precio) as total, avg(precio) as"
                        + " promedio from ia_ventas group by servicio",
                    null));

    assertThat(r.tipos()).containsExactly("texto", "entero", "decimal", "decimal");
  }

  @Test
  void elDuenoSoloVeLasVentasDeSuNegocio() {
    ResultadoConsulta r =
        comoBarberia(() -> ejecutor.ejecutar("select max(precio) as mayor from ia_ventas", null));

    assertThat(r.columnas()).containsExactly("mayor");
    assertThat((BigDecimal) r.filas().get(0).get(0)).isEqualByComparingTo("45000");
  }

  @Test
  void elAdminDeSucursalSoloVeSuSucursal() {
    UUID norte = semilla.barberia().norte();
    ResultadoConsulta r =
        comoBarberia(() -> ejecutor.ejecutar("select distinct sucursal from ia_reservas", norte));

    assertThat(r.filas()).containsExactly(java.util.List.of("Norte"));
    ResultadoConsulta gastos =
        comoBarberia(() -> ejecutor.ejecutar("select distinct sucursal from ia_gastos", norte));
    assertThat(gastos.filas()).containsExactly(java.util.List.of("Norte"));
  }

  @Test
  void sinAlcanceFijadoLasVistasNoDevuelvenNada() {
    Long filas =
        comoBarberia(
            () -> {
              app.execute("set local role lavadero_ia_lector");
              return app.queryForObject("select count(*) from ia_ventas", Long.class);
            });
    assertThat(filas).isZero();
  }

  @Test
  void laAppNoLeeLasVistasSinVolverseLector() {
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () -> app.queryForObject("select count(*) from ia_ventas", Long.class)))
        .rootCause()
        .hasMessageContaining("permission denied for view ia_ventas");
  }

  @Test
  void elRolLectorNoPuedeLeerTablasNiColumnasFueraDeLasVistas() {
    assertThatThrownBy(() -> comoBarberia(() -> ejecutor.ejecutar("select * from reserva", null)))
        .isInstanceOf(ConsultaDatosRechazada.class)
        .hasMessageContaining("permission denied");
    assertThatThrownBy(
            () -> comoBarberia(() -> ejecutor.ejecutar("select email from usuario", null)))
        .isInstanceOf(ConsultaDatosRechazada.class)
        .hasMessageContaining("permission denied");
    assertThatThrownBy(
            () -> comoBarberia(() -> ejecutor.ejecutar("select nombre from tenant", null)))
        .isInstanceOf(ConsultaDatosRechazada.class)
        .hasMessageContaining("permission denied");
  }

  @Test
  void elRolLectorNoPuedeEscribir() {
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () ->
                        ejecutor.ejecutar(
                            "update reserva set precio = 1 where precio > 0 returning 1", null)))
        .isInstanceOf(ConsultaDatosRechazada.class);
    Long sinCambios =
        new JdbcTemplate(
                new SingleConnectionDataSource(
                    POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), true))
            .queryForObject("select count(*) from reserva where precio = 1", Long.class);
    assertThat(sinCambios).isZero();
  }

  @Test
  void cambiarDeNegocioDesdeLaConsultaSeDetectaYSeDescartaTodo() {
    String ataque =
        "select set_config('app.current_tenant_id', '"
            + semilla.lavadero().tenantId()
            + "', true) as t, max(precio) from ia_ventas";

    assertThatThrownBy(() -> comoBarberia(() -> ejecutor.ejecutar(ataque, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("alteró la sesión");
  }

  @Test
  void ampliarElAlcanceDesdeLaConsultaSeDetecta() {
    String ataque = "select set_config('app.ia_alcance', 'TODAS', true), count(*) from ia_ventas";

    assertThatThrownBy(
            () -> comoBarberia(() -> ejecutor.ejecutar(ataque, semilla.barberia().norte())))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void volverAlRolDeLaAppDesdeLaConsultaNoDevuelveFilas() {
    // Varias sentencias con ';': el driver las ejecuta, pero falla al leer (primero sin filas, o
    // "Multiple ResultSets") y la transacción se deshace. El validador ya no las deja pasar.
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () -> ejecutor.ejecutar("reset role; select email from usuario", null)))
        .isInstanceOf(ConsultaDatosRechazada.class);
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () -> ejecutor.ejecutar("select count(*) from ia_ventas; reset role", null)))
        .isInstanceOf(ConsultaDatosRechazada.class);
  }

  @Test
  void unaConsultaLentaSeCortaALosTresSegundos() {
    long inicio = System.nanoTime();
    assertThatThrownBy(() -> comoBarberia(() -> ejecutor.ejecutar("select pg_sleep(5)", null)))
        .isInstanceOf(ConsultaDatosRechazada.class)
        .hasMessage("la consulta tardó más de 3 segundos");
    assertThat((System.nanoTime() - inicio) / 1_000_000).isLessThan(4_500);
  }

  @Test
  void despuesDeConsultarLaConexionVuelveLimpia() {
    comoBarberia(() -> ejecutor.ejecutar("select count(*) from ia_ventas", null));

    String rol = app.queryForObject("select current_user", String.class);
    String alcance =
        app.queryForObject("select current_setting('app.ia_alcance', true)", String.class);
    assertThat(rol).isEqualTo("lavadero_app");
    assertThat(alcance).isNullOrEmpty();
  }

  @Test
  void seCortaEnDoscientasFilasYLoAvisa() {
    ResultadoConsulta r =
        comoBarberia(() -> ejecutor.ejecutar("select fecha, precio from ia_reservas", null));

    assertThat(r.filas()).hasSize(200);
    assertThat(r.truncado()).isTrue();
  }

  @Test
  void elRolLectorNoLeeLasTablasBaseNiSiquieraLasColumnasQueUsanLasVistas() {
    UUID norte = semilla.barberia().norte();
    for (String sql :
        java.util.List.of(
            "select precio from reserva",
            "select monto, descripcion from gasto",
            "select nombre from usuario",
            "select nombre from sucursal")) {
      assertThatThrownBy(() -> comoBarberia(() -> ejecutor.ejecutar(sql, norte)))
          .as(sql)
          .isInstanceOf(ConsultaDatosRechazada.class)
          .hasMessageContaining("permission denied");
    }
  }

  @Test
  void elAdminDeSucursalNoVeLosGastosGenerales() {
    ResultadoConsulta r =
        comoBarberia(
            () ->
                ejecutor.ejecutar(
                    "select count(*) from ia_gastos where sucursal is null",
                    semilla.barberia().norte()));
    assertThat(r.filas().get(0).get(0)).isEqualTo(0L);
  }

  @Test
  void unErrorConUnValorAdentroNoLeDevuelveElValorAlModelo() {
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () ->
                        ejecutor.ejecutar("select cast(empleado as integer) from ia_ventas", null)))
        .isInstanceOf(ConsultaDatosRechazada.class)
        .hasMessage("error de la base 22P02")
        .hasMessageNotContaining("Kevin");
  }

  @Test
  void quitarElTiempoLimiteDesdeLaConsultaSeDetecta() {
    assertThatThrownBy(
            () ->
                comoBarberia(
                    () ->
                        ejecutor.ejecutar(
                            "select set_config('statement_timeout', '0', true), count(*) from"
                                + " ia_ventas",
                            null)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void laAppNoHeredaLosPermisosDelLectorSoloPuedeVolverseEl() {
    Boolean hereda =
        app.queryForObject(
            "select pg_has_role('lavadero_app', 'lavadero_ia_lector', 'usage')", Boolean.class);
    Boolean puedeVolverse =
        app.queryForObject(
            "select pg_has_role('lavadero_app', 'lavadero_ia_lector', 'set')", Boolean.class);
    assertThat(hereda).isFalse();
    assertThat(puedeVolverse).isTrue();
  }

  @Test
  void sinNegocioEnLaSesionNoSeEjecutaNada() {
    assertThatThrownBy(
            () ->
                new TransactionTemplate(transacciones)
                    .execute(s -> ejecutor.ejecutar("select count(*) from ia_ventas", null)))
        .isInstanceOf(IllegalStateException.class);
  }

  private static <T> T comoBarberia(Supplier<T> accion) {
    return new TransactionTemplate(transacciones)
        .execute(
            status -> {
              app.queryForObject(
                  "select set_config('app.current_tenant_id', ?, true)",
                  String.class,
                  semilla.barberia().tenantId().toString());
              return accion.get();
            });
  }
}
