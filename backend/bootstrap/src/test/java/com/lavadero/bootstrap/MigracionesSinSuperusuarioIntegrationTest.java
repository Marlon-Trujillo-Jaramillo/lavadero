package com.lavadero.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Corre TODAS las migraciones como en Neon: con un dueño de la base que no es superusuario pero
 * puede crear roles ({@code neondb_owner}), en PostgreSQL 17. Las demás pruebas migran como
 * superusuario, que se salta reglas de permisos. Así se escapó que V35 cambiaba el dueño de las
 * vistas a un rol sin CREATE en el esquema: en local pasaba y en Neon habría tumbado el deploy.
 */
@Testcontainers
class MigracionesSinSuperusuarioIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
          DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

  @Test
  void todasLasMigracionesCorrenConUnDuenoSinSuperusuario() throws Exception {
    // Lo que en Neon ya viene hecho: el dueño, su base y las extensiones permitidas.
    try (Connection c =
            DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Statement s = c.createStatement()) {
      s.execute("create role neondb_owner login password 'neon' createdb createrole nosuperuser");
      s.execute("create database neondb owner neondb_owner");
    }
    String url = POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/neondb");
    try (Connection c =
            DriverManager.getConnection(url, POSTGRES.getUsername(), POSTGRES.getPassword());
        Statement s = c.createStatement()) {
      s.execute("create extension vector");
      s.execute("create extension unaccent");
    }

    Flyway.configure()
        .dataSource(url, "neondb_owner", "neon")
        .locations("classpath:db/migration")
        .load()
        .migrate();

    var app = new JdbcTemplate(new DriverManagerDataSource(url, "lavadero_app", "lavadero_app"));
    assertThat(
            app.queryForList(
                "select viewowner from pg_views where viewname like 'ia\\_%'", String.class))
        .hasSize(3)
        .containsOnly("lavadero_ia_vistas");
    assertThat(
            app.queryForObject(
                "select has_schema_privilege('lavadero_ia_vistas', 'public', 'CREATE')",
                Boolean.class))
        .isFalse();
  }
}
