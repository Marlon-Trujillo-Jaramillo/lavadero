package com.lavadero.assistant.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.assistant.domain.model.CategoriaConocimiento;
import com.lavadero.assistant.domain.model.DocumentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.ModoBusqueda;
import com.lavadero.assistant.domain.model.ResumenDocumento;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * La base de conocimiento contra Postgres real con pgvector. Flyway corre como superusuario y el
 * adaptador como {@code lavadero_app}: con un solo usuario la prueba pasaría aunque la RLS no
 * existiera (ver rls-guardian).
 */
@Testcontainers
class ConocimientoRlsIntegrationTest {

  private static final UUID PLAN = UUID.fromString("00000000-0000-0000-0000-000000000001");

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  private static JdbcTemplate admin;
  private static JdbcTemplate app;
  private static DataSourceTransactionManager transacciones;
  private static BaseConocimientoRepositoryAdapter repositorio;

  private UUID lavadero;
  private UUID barberia;

  @BeforeAll
  static void migrar() {
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration")
        .load()
        .migrate();
    admin =
        new JdbcTemplate(
            new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
    var dataSource =
        new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "lavadero_app", "lavadero_app");
    app = new JdbcTemplate(dataSource);
    transacciones = new DataSourceTransactionManager(dataSource);
    repositorio = new BaseConocimientoRepositoryAdapter(new NamedParameterJdbcTemplate(app));
  }

  @BeforeEach
  void negocios() {
    lavadero = crearTenant();
    barberia = crearTenant();
    guardar(lavadero, "Política de cancelación", "Puedes cancelar sin costo hasta 2 horas antes.");
    guardar(barberia, "Política de cancelación", "Puedes cancelar sin costo hasta 3 horas antes.");
  }

  @Test
  void laBusquedaDeUnNegocioNuncaTraeFragmentosDeOtro() {
    List<FragmentoRecuperado> delLavadero =
        comoTenant(
            lavadero,
            () ->
                repositorio.buscar(
                    "politica de cancelacion", vector(1f), ModoBusqueda.HIBRIDA, 20, 10));

    assertThat(delLavadero)
        .extracting(FragmentoRecuperado::texto)
        .containsExactly("Puedes cancelar sin costo hasta 2 horas antes.");
  }

  @Test
  void laListaYLosPendientesDeVectorSonSoloDelNegocio() {
    assertThat(comoTenant(barberia, () -> repositorio.listar()))
        .extracting(r -> r.documento().getTenantId())
        .containsExactly(barberia);
    assertThat(comoTenant(lavadero, () -> repositorio.sinVector(10))).isEmpty();
  }

  @Test
  void sinTenantFijadoNoSeVeNada() {
    List<ResumenDocumento> sinTenant =
        new TransactionTemplate(transacciones).execute(s -> repositorio.listar());
    assertThat(sinTenant).isEmpty();
  }

  @Test
  void unNegocioNoPuedeEscribirDocumentosAnombreDeOtro() {
    DocumentoConocimiento ajeno =
        DocumentoConocimiento.nuevo(
            barberia, "Intruso", CategoriaConocimiento.OTRO, "texto", Instant.now());

    assertThatThrownBy(() -> comoTenant(lavadero, () -> guardarComo(ajeno)))
        .rootCause()
        .hasMessageContaining("row-level security policy");
  }

  @Test
  void unNegocioNoPuedeBorrarDocumentosDeOtro() {
    UUID documentoBarberia =
        comoTenant(barberia, () -> repositorio.listar()).get(0).documento().getId();

    assertThat(comoTenant(lavadero, () -> repositorio.eliminar(documentoBarberia))).isFalse();
    assertThat(comoTenant(barberia, () -> repositorio.buscar(documentoBarberia))).isPresent();
  }

  @Test
  void unFragmentoNoPuedeColgarDeUnDocumentoDeOtroNegocio() {
    UUID documentoBarberia =
        comoTenant(barberia, () -> repositorio.listar()).get(0).documento().getId();

    // Como superusuario (sin RLS) para probar solo la FK compuesta.
    assertThatThrownBy(
            () ->
                admin.update(
                    "insert into fragmento_conocimiento (id, tenant_id, documento_id, orden,"
                        + " titulo, texto) values (?, ?, ?, 9, 't', 'x')",
                    UUID.randomUUID(),
                    lavadero,
                    documentoBarberia))
        .hasMessageContaining("fk_fragmento_documento_mismo_tenant");
  }

  @Test
  void editarReemplazaLosFragmentosYSinVectorSeEncuentraPorTexto() {
    ResumenDocumento antes = comoTenant(lavadero, () -> repositorio.listar()).get(0);
    DocumentoConocimiento editado =
        antes
            .documento()
            .editado(
                "Política de cancelación",
                CategoriaConocimiento.POLITICA,
                "Cancela gratis hasta 2 horas antes.\n\nDespués cobramos la mitad.",
                true,
                Instant.now());
    comoTenant(
        lavadero,
        () -> {
          repositorio.guardar(
              editado,
              List.of(
                  fragmento(editado, 0, "Cancela gratis hasta 2 horas antes.", null),
                  fragmento(editado, 1, "Después cobramos la mitad.", null)));
          return null;
        });

    assertThat(comoTenant(lavadero, () -> repositorio.listar()))
        .singleElement()
        .satisfies(
            r -> {
              assertThat(r.fragmentos()).isEqualTo(2);
              assertThat(r.fragmentosSinVector()).isEqualTo(2);
            });
    assertThat(
            comoTenant(
                lavadero,
                () -> repositorio.buscar("¿cobran la mitad?", null, ModoBusqueda.HIBRIDA, 20, 3)))
        .extracting(FragmentoRecuperado::texto)
        .containsExactly("Después cobramos la mitad.");
  }

  @Test
  void revectorizarCompletaLosFragmentosSinVectorYLosVuelveBuscablesPorVector() {
    ResumenDocumento r = comoTenant(lavadero, () -> repositorio.listar()).get(0);
    FragmentoConocimiento sinVector = fragmento(r.documento(), 0, "Hasta 2 horas antes.", null);
    comoTenant(
        lavadero,
        () -> {
          repositorio.guardar(r.documento(), List.of(sinVector));
          return null;
        });
    assertThat(comoTenant(lavadero, () -> repositorio.sinVector(10))).hasSize(1);

    comoTenant(
        lavadero,
        () -> {
          repositorio.fijarVectores(java.util.Map.of(sinVector.id(), vector(1f)));
          return null;
        });

    assertThat(comoTenant(lavadero, () -> repositorio.sinVector(10))).isEmpty();
    assertThat(
            comoTenant(
                lavadero, () -> repositorio.buscar("", vector(1f), ModoBusqueda.VECTOR, 20, 3)))
        .extracting(FragmentoRecuperado::similitud)
        .containsExactly(1.0);
  }

  @Test
  void unDocumentoInactivoNoSeBusca() {
    ResumenDocumento r = comoTenant(lavadero, () -> repositorio.listar()).get(0);
    DocumentoConocimiento inactivo =
        r.documento()
            .editado(
                r.documento().getTitulo(),
                r.documento().getCategoria(),
                r.documento().getContenido(),
                false,
                Instant.now());
    comoTenant(
        lavadero,
        () -> {
          repositorio.guardar(
              inactivo, List.of(fragmento(inactivo, 0, r.documento().getContenido(), vector(1f))));
          return null;
        });

    assertThat(
            comoTenant(
                lavadero,
                () -> repositorio.buscar("cancelar", vector(1f), ModoBusqueda.HIBRIDA, 20, 3)))
        .isEmpty();
  }

  private Void guardar(UUID tenant, String titulo, String contenido) {
    DocumentoConocimiento d =
        DocumentoConocimiento.nuevo(
            tenant, titulo, CategoriaConocimiento.POLITICA, contenido, Instant.now());
    return comoTenant(
        tenant,
        () -> {
          repositorio.guardar(d, List.of(fragmento(d, 0, contenido, vector(1f))));
          return null;
        });
  }

  private Void guardarComo(DocumentoConocimiento d) {
    repositorio.guardar(d, List.of());
    return null;
  }

  private static FragmentoConocimiento fragmento(
      DocumentoConocimiento d, int orden, String texto, float[] vector) {
    return new FragmentoConocimiento(
        UUID.randomUUID(), d.getId(), orden, d.getTitulo(), texto, vector);
  }

  private static float[] vector(float primero) {
    float[] v = new float[384];
    v[0] = primero;
    return v;
  }

  private static UUID crearTenant() {
    UUID id = UUID.randomUUID();
    admin.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion)"
            + " values (?, 'Negocio', ?, ?, 'ACTIVO', ?, ?)",
        id,
        "NIT-" + id,
        "slug-" + id.toString().substring(0, 8),
        PLAN,
        Timestamp.from(Instant.now()));
    return id;
  }

  private static <T> T comoTenant(UUID tenantId, Supplier<T> accion) {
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
}
