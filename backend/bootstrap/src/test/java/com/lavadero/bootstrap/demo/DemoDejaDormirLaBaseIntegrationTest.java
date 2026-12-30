package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.bootstrap.Application;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Timestamp;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

// Spec 034: la app real con el perfil del demo. Mientras solo llegan pings de salud, nada debe
// consultar la base; si algo lo hace, Neon no se suspende y se agota la cuota del mes.
@SpringBootTest(
    classes = Application.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "lavadero.mensajeria.reposo-tras=PT2S")
@ActiveProfiles("demo")
@Testcontainers
class DemoDejaDormirLaBaseIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  @DynamicPropertySource
  static void base(DynamicPropertyRegistry registro) {
    registro.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    registro.add("spring.flyway.user", POSTGRES::getUsername);
    registro.add("spring.flyway.password", POSTGRES::getPassword);
    registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registro.add("spring.datasource.username", () -> "lavadero_app");
    registro.add("spring.datasource.password", () -> "lavadero_app");
    registro.add(
        "lavadero.security.jwt.secret", () -> Base64.getEncoder().encodeToString(new byte[64]));
  }

  @Autowired private TestRestTemplate http;
  @Autowired private HikariDataSource pool;

  @Test
  void soloConPingsDeSaludNadieConsultaLaBaseYUnaVisitaReactivaElRelay() throws Exception {
    JdbcTemplate observador =
        new JdbcTemplate(
            new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
    Thread.sleep(4_000); // pasa el reposo de 2 s y termina lo que estuviera en curso
    Timestamp enReposo = ahora(observador);

    for (int i = 0; i < 4; i++) {
      assertThat(http.getForEntity("/actuator/health", String.class).getStatusCode().value())
          .isEqualTo(200);
      Thread.sleep(1_000);
    }

    assertThat(consultasDesde(observador, enReposo)).isZero();
    // Sin conexiones ociosas que renovar: abrir una también despierta la base.
    assertThat(pool.getMinimumIdle()).isZero();

    // Sin sesión: la petición se rechaza (401) sin tocar la base, así que lo que se vea es el
    // relay.
    Timestamp visita = ahora(observador);
    assertThat(http.getForEntity("/api/v1/reservas", String.class).getStatusCode().value())
        .isEqualTo(401);
    Thread.sleep(1_800);
    assertThat(consultasDesde(observador, visita)).isPositive();
  }

  private static Timestamp ahora(JdbcTemplate observador) {
    return observador.queryForObject("select clock_timestamp()", Timestamp.class);
  }

  private static long consultasDesde(JdbcTemplate observador, Timestamp desde) {
    return observador.queryForObject(
        "select count(*) from pg_stat_activity where usename = 'lavadero_app' and query_start > ?",
        Long.class,
        desde);
  }
}
