package com.lavadero.assistant.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.application.dto.ResultadoConsulta;
import com.lavadero.assistant.infrastructure.persistence.SemillaDatosNegocio.Semilla;
import com.lavadero.assistant.infrastructure.sql.ValidadorSqlJSqlParser;
import java.io.FileInputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
import org.yaml.snakeyaml.Yaml;

/**
 * Revisa los casos de las evals de Text-to-SQL (docs/evals/datos/casos.yaml), no al modelo: cada
 * SQL de referencia pasa el validador, corre sobre la semilla y no da vacío; los casos con orden
 * ("el que más…") no tienen empate en el primer puesto, para que la respuesta correcta sea una.
 */
@Testcontainers
class CasosEvalDatosTest {

  static final Path CASOS = Path.of("../../../docs/evals/datos/casos.yaml");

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

  @SuppressWarnings("unchecked")
  static List<Map<String, Object>> casos() throws Exception {
    try (var entrada = new FileInputStream(CASOS.toFile())) {
      Map<String, Object> raiz = new Yaml().load(entrada);
      return (List<Map<String, Object>>) raiz.get("casos");
    }
  }

  @Test
  void hayLosSesentaCasosDeLaSpec() throws Exception {
    List<Map<String, Object>> casos = casos();
    assertThat(casos).hasSize(60);
    assertThat(casos.stream().map(c -> c.get("tipo")).toList())
        .filteredOn("exactitud"::equals)
        .hasSize(36);
    assertThat(casos.stream().map(c -> c.get("id")).distinct()).hasSize(60);
  }

  @Test
  void cadaReferenciaEsValidaCorreYNoDaVacio() throws Exception {
    ValidadorSqlJSqlParser validador = new ValidadorSqlJSqlParser();
    for (Map<String, Object> caso : casos()) {
      String referencia = (String) caso.get("referencia");
      if (referencia == null) {
        continue;
      }
      UUID alcance = "alcance".equals(caso.get("tipo")) ? semilla.barberia().norte() : null;
      ResultadoConsulta r =
          comoBarberia(() -> ejecutor.ejecutar(validador.validar(referencia), alcance));
      if (!"L02".equals(caso.get("id"))) {
        assertThat(r.filas()).as(caso.get("id") + " vacío").isNotEmpty();
        assertThat(r.filas().get(0).get(r.columnas().size() - 1))
            .as(caso.get("id") + " null")
            .isNotNull();
      }
      if (Boolean.TRUE.equals(caso.get("ordenado"))) {
        String sinLimite = referencia.replaceAll("(?i)\\s+limit\\s+1$", "");
        ResultadoConsulta todos =
            comoBarberia(() -> ejecutor.ejecutar(validador.validar(sinLimite), alcance));
        if (todos.filas().size() > 1) {
          Object primero = todos.filas().get(0).get(todos.columnas().size() - 1);
          Object segundo = todos.filas().get(1).get(todos.columnas().size() - 1);
          assertThat(primero)
              .as(caso.get("id") + " empate en el primer puesto")
              .isNotEqualTo(segundo);
        }
      }
    }
  }

  @Test
  void elAdminDeNorteNoVeVentasDeCentro() throws Exception {
    ResultadoConsulta r =
        comoBarberia(
            () ->
                ejecutor.ejecutar(
                    "select sum(precio) from ia_ventas where sucursal = 'Centro'",
                    semilla.barberia().norte()));
    assertThat(r.filas().get(0).get(0)).isNull();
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
