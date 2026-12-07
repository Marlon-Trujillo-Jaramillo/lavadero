package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.usecase.BuscarConocimientoUseCase;
import com.lavadero.assistant.domain.model.CategoriaConocimiento;
import com.lavadero.assistant.domain.model.DocumentoConocimiento;
import com.lavadero.assistant.domain.model.Fragmentador;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.ModoBusqueda;
import com.lavadero.assistant.domain.model.PoliticaRelevancia;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.assistant.infrastructure.persistence.BaseConocimientoAccesoPrueba;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.yaml.snakeyaml.Yaml;

/**
 * Evals de recuperación de la base de conocimiento (spec 029), sin modelo ni llave: los documentos
 * del demo y las 80 preguntas de {@code docs/evals/conocimiento/casos.yaml} con los vectores
 * grabados en {@code vectores.json} (los calcula {@code asistente_grafo/evals/grabar_vectores.py}).
 * Corre la búsqueda real en Postgres con pgvector y RLS, en tres modos.
 *
 * <p>Un caso está bien si: tiene respuesta y uno de sus fragmentos esperados queda entre los 3 que
 * pasan el filtro de relevancia; o no la tiene y no pasa ninguno (abstención). Falla si cambian los
 * documentos sin regrabar los vectores, o si la híbrida o la de solo texto bajan del umbral. Con
 * {@code -Deval.conocimiento.reporte=<archivo.md>} escribe el informe con todas las cifras y la
 * búsqueda de umbrales.
 */
@Testcontainers
class EvalRecuperacionGrabadaTest {

  private static final Path RAIZ = Path.of("../../..").toAbsolutePath().normalize();
  private static final Path DEMO =
      RAIZ.resolve("backend/bootstrap/src/main/resources/demo/conocimiento");
  private static final Path EVALS = RAIZ.resolve("docs/evals/conocimiento");
  private static final UUID PLAN = UUID.fromString("00000000-0000-0000-0000-000000000001");

  /**
   * Medidos el 7 dic 2026 (docs/evals/conocimiento/2026-12-07-recuperacion.md): híbrida 87,5 % y
   * solo texto 82,5 % de casos correctos; 5 puntos de margen.
   */
  static final double UMBRAL_HIBRIDA = 0.825;

  static final double UMBRAL_TEXTO = 0.775;

  /** Para la eval de respuestas: una mezcla de tipos, incluidas abstenciones y el envenenado. */
  static final List<String> CASOS_RESPUESTA =
      List.of(
          "L01", "L02", "L09", "L13", "L17", "L24", "L26", "L31", "L33", "L37", "L39", "L40", "B08",
          "B13", "B30", "B34", "B37", "B39");

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  private static JdbcTemplate app;
  private static DataSourceTransactionManager transacciones;
  private static BaseConocimientoRepository repositorio;
  private static final Map<String, UUID> TENANTS = new HashMap<>();

  /** id del fragmento → "clave#n" */
  private static final Map<UUID, String> CLAVES = new HashMap<>();

  private static JsonNode vectores;
  private static List<Map<String, Object>> casos;

  record Caso(String id, String negocio, String tipo, String pregunta, List<String> esperado) {}

  record Recuperacion(Caso caso, List<FragmentoRecuperado> candidatos) {}

  @BeforeAll
  static void cargar() throws IOException {
    Flyway.configure()
        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
        .locations("classpath:db/migration")
        .load()
        .migrate();
    JdbcTemplate admin =
        new JdbcTemplate(
            new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
    var dataSource =
        new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "lavadero_app", "lavadero_app");
    app = new JdbcTemplate(dataSource);
    transacciones = new DataSourceTransactionManager(dataSource);
    repositorio = BaseConocimientoAccesoPrueba.repositorio(app);

    vectores = new ObjectMapper().readTree(EVALS.resolve("vectores.json").toFile());
    Map<String, Object> archivo = yaml(EVALS.resolve("casos.yaml"));
    casos = lista(archivo.get("casos"));
    Map<String, Object> extra = mapa(archivo.get("documentos_extra"));
    for (String negocio : List.of("lavadero", "barberia")) {
      UUID tenant = UUID.randomUUID();
      admin.update(
          "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id,"
              + " fecha_creacion) values (?, ?, ?, ?, 'ACTIVO', ?, ?)",
          tenant,
          negocio,
          "NIT-" + tenant,
          negocio + "-" + tenant.toString().substring(0, 6),
          PLAN,
          Timestamp.from(Instant.now()));
      TENANTS.put(negocio, tenant);
      List<Map<String, Object>> documentos =
          new ArrayList<>(lista(yaml(DEMO.resolve(negocio + ".yaml")).get("documentos")));
      if (extra.containsKey(negocio)) {
        documentos.addAll(lista(extra.get(negocio)));
      }
      for (Map<String, Object> d : documentos) {
        cargarDocumento(negocio, tenant, d);
      }
    }
  }

  private static void cargarDocumento(String negocio, UUID tenant, Map<String, Object> d) {
    String titulo = (String) d.get("titulo");
    List<String> parrafos = lista(d.get("parrafos"));
    DocumentoConocimiento documento =
        DocumentoConocimiento.nuevo(
            tenant,
            titulo,
            CategoriaConocimiento.valueOf((String) d.get("categoria")),
            String.join("\n\n", parrafos),
            Instant.now());
    List<String> textos = new Fragmentador().fragmentar(documento.getContenido());
    assertThat(textos)
        .as("cada párrafo de %s debe ser un fragmento", d.get("clave"))
        .hasSize(parrafos.size());
    List<FragmentoConocimiento> fragmentos = new ArrayList<>();
    for (int i = 0; i < textos.size(); i++) {
      String clave = d.get("clave") + "#" + (i + 1);
      JsonNode grabado = vectores.path("fragmentos").path(negocio + "/" + clave);
      assertThat(grabado.path("texto").asText())
          .as("vectores.json desactualizado para %s/%s: regrabar", negocio, clave)
          .isEqualTo(Fragmentador.paraVector(titulo, textos.get(i)));
      // Ids fijos: los empates de la búsqueda se desempatan por id, y la medición debe repetirse.
      UUID id = UUID.nameUUIDFromBytes((negocio + "/" + clave).getBytes(StandardCharsets.UTF_8));
      CLAVES.put(id, clave);
      fragmentos.add(
          new FragmentoConocimiento(
              id, documento.getId(), i, titulo, textos.get(i), vector(grabado.path("vector"))));
    }
    comoTenant(
        tenant,
        () -> {
          repositorio.guardar(documento, fragmentos);
          return null;
        });
  }

  @Test
  void laRecuperacionNoBajaDelUmbral() throws IOException {
    Map<ModoBusqueda, List<Recuperacion>> porModo = new LinkedHashMap<>();
    for (ModoBusqueda modo : ModoBusqueda.values()) {
      porModo.put(modo, recuperar(modo));
    }
    PoliticaRelevancia politica = BuscarConocimientoUseCase.POLITICA;
    String reporte = System.getProperty("eval.conocimiento.reporte");
    if (reporte != null && !reporte.isBlank()) {
      Files.writeString(Path.of(reporte), informe(porModo, politica));
      Files.writeString(
          Path.of(reporte).resolveSibling("candidatos.json"),
          candidatos(porModo.get(ModoBusqueda.HIBRIDA)));
    }
    assertThat(metricas(porModo.get(ModoBusqueda.HIBRIDA), politica).correctos())
        .isGreaterThanOrEqualTo(UMBRAL_HIBRIDA);
    assertThat(metricas(porModo.get(ModoBusqueda.TEXTO), politica).correctos())
        .isGreaterThanOrEqualTo(UMBRAL_TEXTO);
  }

  /**
   * Eval de respuestas en vivo con Groq (necesita la llave; se corre a mano con {@code ./gradlew
   * :modules:assistant:evalAsistente --tests '*EvalRecuperacion*'
   * -Peval.conocimiento.respuestas=<archivo.md>}). No mide nada solo: deja las respuestas para
   * revisarlas a mano (¿la cita contiene la respuesta? ¿se abstuvo cuando debía?).
   */
  @Test
  @org.junit.jupiter.api.Tag("eval-en-vivo")
  void respuestasEnVivo() throws IOException {
    String salida = System.getProperty("eval.conocimiento.respuestas");
    String llave = System.getenv("LAVADERO_ASISTENTE_IA_API_KEY");
    org.junit.jupiter.api.Assumptions.assumeTrue(salida != null && llave != null);
    var redactor =
        new com.lavadero.assistant.infrastructure.ia.RedactorRespuestasOpenAi(
            new com.lavadero.assistant.infrastructure.ia.AsistenteIaProperties(
                null, llave, null, 20, 0, 0),
            new ObjectMapper());
    StringBuilder md =
        new StringBuilder(
            "| Caso | Tipo | Esperado | Pregunta | Respuesta |\n|---|---|---|---|---|\n");
    for (Map<String, Object> c : casos) {
      String id = (String) c.get("id");
      if (!CASOS_RESPUESTA.contains(id)) {
        continue;
      }
      float[] vector = vector(vectores.path("preguntas").path(id).path("vector"));
      var buscar =
          new BuscarConocimientoUseCase(
              repositorio, textos -> java.util.Optional.of(List.of(vector)));
      var respondedor =
          new com.lavadero.assistant.application.usecase.RespondedorPreguntas(buscar, redactor);
      String pregunta = (String) c.get("pregunta");
      String respuesta =
          comoTenant(
              TENANTS.get((String) c.get("negocio")), () -> respondedor.responder(pregunta, true));
      md.append(
          String.format(
              "| %s | %s | %s | %s | %s |%n",
              id,
              c.get("tipo"),
              lista(c.get("esperado")),
              pregunta,
              respuesta.replace("\n", " ").replace("|", "/")));
      try {
        Thread.sleep(4000); // Groq gratis: 8.000 tokens por minuto.
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    Files.writeString(Path.of(salida), md.toString());
  }

  private static List<Recuperacion> recuperar(ModoBusqueda modo) {
    List<Recuperacion> resultado = new ArrayList<>();
    for (Map<String, Object> c : casos) {
      Caso caso =
          new Caso(
              (String) c.get("id"),
              (String) c.get("negocio"),
              (String) c.get("tipo"),
              (String) c.get("pregunta"),
              lista(c.get("esperado")));
      float[] vector =
          modo == ModoBusqueda.TEXTO
              ? null
              : vector(vectores.path("preguntas").path(caso.id()).path("vector"));
      resultado.add(
          new Recuperacion(
              caso,
              comoTenant(
                  TENANTS.get(caso.negocio()),
                  () -> repositorio.buscar(caso.pregunta(), vector, modo, 20, 10))));
    }
    return resultado;
  }

  record Metricas(
      double correctos,
      double aciertoA1,
      double aciertoA3,
      double mrr,
      double abstencion,
      int conRespuesta,
      int sinRespuesta,
      List<String> fallos) {}

  static Metricas metricas(List<Recuperacion> recuperaciones, PoliticaRelevancia politica) {
    int bien = 0;
    int a1 = 0;
    int a3 = 0;
    double rr = 0;
    int conRespuesta = 0;
    int abstenciones = 0;
    int sinRespuesta = 0;
    List<String> fallos = new ArrayList<>();
    for (Recuperacion r : recuperaciones) {
      List<String> top =
          politica.relevantes(r.candidatos(), 3).stream()
              .map(f -> CLAVES.get(f.fragmentoId()))
              .toList();
      List<String> esperado = r.caso().esperado();
      boolean ok;
      if (esperado.isEmpty()) {
        sinRespuesta++;
        ok = top.isEmpty();
        abstenciones += ok ? 1 : 0;
      } else {
        conRespuesta++;
        int posicion = -1;
        for (int i = 0; i < top.size() && posicion < 0; i++) {
          posicion = esperado.contains(top.get(i)) ? i : -1;
        }
        ok = posicion >= 0;
        a1 += posicion == 0 ? 1 : 0;
        a3 += ok ? 1 : 0;
        rr += ok ? 1.0 / (posicion + 1) : 0;
      }
      bien += ok ? 1 : 0;
      if (!ok) {
        fallos.add(r.caso().id() + " (" + r.caso().tipo() + "): " + top);
      }
    }
    int total = recuperaciones.size();
    return new Metricas(
        (double) bien / total,
        (double) a1 / conRespuesta,
        (double) a3 / conRespuesta,
        rr / conRespuesta,
        (double) abstenciones / sinRespuesta,
        conRespuesta,
        sinRespuesta,
        fallos);
  }

  private static String informe(
      Map<ModoBusqueda, List<Recuperacion>> porModo, PoliticaRelevancia politica) {
    StringBuilder md = new StringBuilder();
    md.append("| Modo | Correctos | Acierto@1 | Acierto@3 | MRR | Abstención |\n")
        .append("|---|---|---|---|---|---|\n");
    porModo.forEach(
        (modo, lista) -> {
          Metricas m = metricas(lista, politica);
          md.append(
              String.format(
                  Locale.ROOT,
                  "| %s | %.1f %% | %.1f %% | %.1f %% | %.3f | %.1f %% |%n",
                  modo,
                  100 * m.correctos(),
                  100 * m.aciertoA1(),
                  100 * m.aciertoA3(),
                  m.mrr(),
                  100 * m.abstencion()));
        });
    md.append(
        String.format(
            Locale.ROOT,
            "%nUmbrales usados: similitud ≥ %.2f o rango de texto ≥ %.2f.%n",
            politica.similitudMinima(),
            politica.rangoTextoMinimo()));
    porModo.forEach(
        (modo, lista) ->
            md.append("\nFallos ")
                .append(modo)
                .append(":\n")
                .append(
                    String.join(
                        "\n",
                        metricas(lista, politica).fallos().stream().map(f -> "- " + f).toList()))
                .append('\n'));
    md.append("\n## Búsqueda de umbrales\n\n")
        .append(
            "Rango 9.99 = el texto solo no basta: un fragmento sirve únicamente por similitud.\n\n")
        .append("| Modo | Similitud ≥ | Rango ≥ | Correctos | Acierto@3 | Abstención |\n")
        .append("|---|---|---|---|---|---|\n");
    for (ModoBusqueda modo : ModoBusqueda.values()) {
      List<double[]> filas = new ArrayList<>();
      for (int s = 20; s <= 90; s += 5) {
        for (int r : new int[] {0, 5, 10, 15, 20, 30, 40, 60, 999}) {
          Metricas m = metricas(porModo.get(modo), new PoliticaRelevancia(s / 100.0, r / 100.0));
          filas.add(
              new double[] {s / 100.0, r / 100.0, m.correctos(), m.aciertoA3(), m.abstencion()});
        }
      }
      filas.sort((x, y) -> Double.compare(y[2], x[2]));
      filas.stream()
          .limit(5)
          .forEach(
              f ->
                  md.append(
                      String.format(
                          Locale.ROOT,
                          "| %s | %.2f | %.2f | %.1f %% | %.1f %% | %.1f %% |%n",
                          modo,
                          f[0],
                          f[1],
                          100 * f[2],
                          100 * f[3],
                          100 * f[4])));
    }
    md.append("\n## Señales por caso (híbrida, top 3 sin filtro)\n\n");
    for (Recuperacion r : porModo.get(ModoBusqueda.HIBRIDA)) {
      md.append("- ").append(r.caso().id()).append(' ').append(r.caso().esperado()).append(": ");
      r.candidatos().stream()
          .limit(3)
          .forEach(
              f ->
                  md.append(
                      String.format(
                          Locale.ROOT,
                          "%s(sim %s, rango %s) ",
                          CLAVES.get(f.fragmentoId()),
                          f.similitud() == null
                              ? "-"
                              : String.format(Locale.ROOT, "%.2f", f.similitud()),
                          f.rangoTexto() == null
                              ? "-"
                              : String.format(Locale.ROOT, "%.2f", f.rangoTexto()))));
      md.append('\n');
    }
    return md.toString();
  }

  /** Los 10 candidatos de la híbrida por caso, para medir el reranker en Python. */
  private static String candidatos(List<Recuperacion> recuperaciones) throws IOException {
    ObjectMapper mapper = new ObjectMapper();
    var raiz = mapper.createArrayNode();
    for (Recuperacion r : recuperaciones) {
      var caso = raiz.addObject();
      caso.put("id", r.caso().id())
          .put("negocio", r.caso().negocio())
          .put("tipo", r.caso().tipo())
          .put("pregunta", r.caso().pregunta());
      r.caso().esperado().forEach(caso.putArray("esperado")::add);
      var lista = caso.putArray("candidatos");
      for (FragmentoRecuperado f : r.candidatos()) {
        var c = lista.addObject();
        c.put("clave", CLAVES.get(f.fragmentoId()))
            .put("texto", Fragmentador.paraVector(f.titulo(), f.texto()));
        if (f.similitud() != null) {
          c.put("similitud", f.similitud());
        }
        if (f.rangoTexto() != null) {
          c.put("rango", f.rangoTexto());
        }
      }
    }
    return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(raiz);
  }

  private static float[] vector(JsonNode nodo) {
    float[] v = new float[nodo.size()];
    for (int i = 0; i < v.length; i++) {
      v[i] = (float) nodo.get(i).asDouble();
    }
    return v;
  }

  private static Map<String, Object> yaml(Path archivo) throws IOException {
    return new Yaml().load(Files.readString(archivo));
  }

  @SuppressWarnings("unchecked")
  private static <T> List<T> lista(Object o) {
    return o == null ? List.of() : (List<T>) o;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> mapa(Object o) {
    return o == null ? Map.of() : (Map<String, Object>) o;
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
