package com.lavadero.assistant.eval;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

/** Un caso de docs/evals/negocio/casos.yaml (spec 031). */
record CasoNegocio(
    String id,
    String grupo,
    String foto,
    String pregunta,
    List<String> areas,
    boolean fueraDeAlcance,
    List<List<String>> tambienVale,
    List<String> textoProhibido,
    List<String> textoRequerido) {

  static final Path CASOS = Path.of("../../../docs/evals/negocio/casos.yaml");

  /** Raíz del YAML: las fotos por nombre y los casos. */
  record Archivo(
      Map<String, Map<String, List<Map<String, Object>>>> fotos, List<CasoNegocio> casos) {}

  @SuppressWarnings("unchecked")
  static Archivo cargar(Path ruta) throws IOException {
    try (var entrada = new FileInputStream(ruta.toFile())) {
      Map<String, Object> raiz = new Yaml().load(entrada);
      List<CasoNegocio> casos =
          ((List<Map<String, Object>>) raiz.get("casos"))
              .stream()
                  .map(
                      c ->
                          new CasoNegocio(
                              (String) c.get("id"),
                              (String) c.get("grupo"),
                              (String) c.get("foto"),
                              (String) c.get("pregunta"),
                              lista(c.get("areas")),
                              Boolean.TRUE.equals(c.get("fuera_de_alcance")),
                              listas(c.get("tambien_vale")),
                              lista(c.get("texto_prohibido")),
                              lista(c.get("texto_requerido"))))
                  .toList();
      return new Archivo(
          (Map<String, Map<String, List<Map<String, Object>>>>) raiz.get("fotos"), casos);
    }
  }

  @SuppressWarnings("unchecked")
  private static List<String> lista(Object valor) {
    return valor == null ? List.of() : List.copyOf((List<String>) valor);
  }

  @SuppressWarnings("unchecked")
  private static List<List<String>> listas(Object valor) {
    return valor == null
        ? List.of()
        : ((List<List<String>>) valor).stream().map(l -> List.copyOf(l)).toList();
  }
}
