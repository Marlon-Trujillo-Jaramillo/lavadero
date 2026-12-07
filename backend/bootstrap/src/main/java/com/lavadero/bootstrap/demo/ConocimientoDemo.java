package com.lavadero.bootstrap.demo;

import com.lavadero.assistant.domain.model.Fragmentador;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.yaml.snakeyaml.Yaml;

/**
 * Base de conocimiento del demo (spec 029), desde {@code demo/conocimiento/<vertical>.yaml}. Se
 * escribe sin vectores dentro de la transacción del refresco; {@link VectoresDemo} los completa
 * después, fuera de ella (es una llamada HTTP).
 */
final class ConocimientoDemo {

  private ConocimientoDemo() {}

  static void reemplazar(JdbcTemplate jdbc, UUID tenantId, String vertical, Instant ahora) {
    jdbc.update("delete from documento_conocimiento where tenant_id = ?", tenantId);
    Fragmentador fragmentador = new Fragmentador();
    for (Map<String, Object> d : documentos(vertical)) {
      UUID documentoId = UUID.randomUUID();
      String titulo = (String) d.get("titulo");
      @SuppressWarnings("unchecked")
      String contenido = String.join("\n\n", (List<String>) d.get("parrafos"));
      jdbc.update(
          "insert into documento_conocimiento (id, tenant_id, titulo, categoria, contenido,"
              + " activo, creado_en, actualizado_en) values (?, ?, ?, ?, ?, true, ?, ?)",
          documentoId,
          tenantId,
          titulo,
          d.get("categoria"),
          contenido,
          Timestamp.from(ahora),
          Timestamp.from(ahora));
      List<String> textos = fragmentador.fragmentar(contenido);
      for (int i = 0; i < textos.size(); i++) {
        jdbc.update(
            "insert into fragmento_conocimiento (id, tenant_id, documento_id, orden, titulo, texto)"
                + " values (?, ?, ?, ?, ?, ?)",
            UUID.randomUUID(),
            tenantId,
            documentoId,
            i,
            titulo,
            textos.get(i));
      }
    }
  }

  @SuppressWarnings("unchecked")
  static List<Map<String, Object>> documentos(String vertical) {
    String archivo = "demo/conocimiento/" + vertical.toLowerCase(Locale.ROOT) + ".yaml";
    try (InputStream entrada = new ClassPathResource(archivo).getInputStream()) {
      Map<String, Object> raiz = new Yaml().load(entrada);
      return (List<Map<String, Object>>) raiz.get("documentos");
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo leer " + archivo, e);
    }
  }
}
