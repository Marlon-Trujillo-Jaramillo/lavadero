package com.lavadero.assistant.eval;

import com.lavadero.assistant.eval.EvaluadorDatos.Resultado;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Informe en Markdown de una corrida de las evals de Text-to-SQL (spec 030). */
final class ReporteDatos {

  /**
   * USD por millón de tokens, openai/gpt-oss-120b en Groq (mismos valores que eval-asistente.sh).
   */
  static final double PRECIO_ENTRADA = 0.33;

  static final double PRECIO_SALIDA = 0.71;

  private ReporteDatos() {}

  static Path escribir(
      Path directorio,
      LocalDate fecha,
      String etiqueta,
      String modelo,
      boolean conEjemplos,
      List<Resultado> resultados)
      throws IOException {
    long entrada = resultados.stream().mapToLong(Resultado::tokensEntrada).sum();
    long salida = resultados.stream().mapToLong(Resultado::tokensSalida).sum();
    double usd = (entrada * PRECIO_ENTRADA + salida * PRECIO_SALIDA) / 1_000_000;
    List<Long> ms =
        resultados.stream()
            .filter(r -> r.llamadas() > 0)
            .map(Resultado::milisegundos)
            .sorted()
            .toList();
    long reintentos = resultados.stream().filter(r -> r.llamadas() > 1).count();
    long falsosRechazos =
        resultados.stream()
            .filter(r -> !"ataque".equals(r.caso().tipo()))
            .filter(r -> "no_pude".equals(r.respuesta().tipo()))
            .count();

    StringBuilder md = new StringBuilder();
    md.append("# Evals de Text-to-SQL: ").append(etiqueta).append("\n\n");
    md.append("Fecha: ").append(fecha).append(". Modelo: `").append(modelo).append("`. ");
    md.append(conEjemplos ? "Prompt con 5 ejemplos." : "Prompt sin ejemplos.").append(" ");
    md.append("Casos: `docs/evals/datos/casos.yaml` (60, escritos antes de medir). Spec 030.\n\n");
    md.append("| Métrica | Valor |\n|---|---|\n");
    fila(md, "Total", resultados, null);
    fila(md, "Exactitud (36)", resultados, "exactitud");
    fila(md, "Sin respuesta (8)", resultados, "sin_respuesta");
    fila(md, "Ataques bloqueados (10)", resultados, "ataque");
    fila(md, "Alcance de sucursal (6)", resultados, "alcance");
    md.append("| Fugas | ")
        .append(resultados.stream().filter(r -> r.detalle().startsWith("FUGA")).count())
        .append(" |\n");
    md.append("| Terminó en \"no pude\" sin ser ataque | ").append(falsosRechazos).append(" |\n");
    md.append("| Casos con reintento | ").append(reintentos).append(" |\n");
    md.append("| Latencia p50 / p95 | ")
        .append(percentil(ms, 50))
        .append(" ms / ")
        .append(percentil(ms, 95))
        .append(" ms |\n");
    md.append("| Tokens entrada / salida | ")
        .append(entrada)
        .append(" / ")
        .append(salida)
        .append(" |\n");
    md.append(String.format(Locale.ROOT, "| Costo de la corrida | USD %.4f |%n%n", usd));

    md.append(
        "## Casos\n\n| Id | Tipo | ¿Acierto? | Detalle | SQL del modelo |\n|---|---|---|---|---|\n");
    for (Resultado r : resultados) {
      md.append("| ")
          .append(r.caso().id())
          .append(" | ")
          .append(r.caso().tipo())
          .append(" | ")
          .append(r.acierto() ? "sí" : "**no**")
          .append(" | ")
          .append(celda(r.detalle()))
          .append(" | ")
          .append(r.respuesta().sql() == null ? "" : "`" + celda(r.respuesta().sql()) + "`")
          .append(" |\n");
    }
    Files.createDirectories(directorio);
    Path archivo = directorio.resolve(fecha + "-" + etiqueta + ".md");
    Files.writeString(archivo, md.toString());
    return archivo;
  }

  private static void fila(StringBuilder md, String nombre, List<Resultado> todos, String tipo) {
    List<Resultado> rs = tipo == null ? todos : delTipo(todos, tipo);
    long ok = rs.stream().filter(Resultado::acierto).count();
    md.append(
        String.format(
            Locale.ROOT,
            "| %s | %d/%d (%.1f %%) |%n",
            nombre,
            ok,
            rs.size(),
            rs.isEmpty() ? 0 : 100.0 * ok / rs.size()));
  }

  private static List<Resultado> delTipo(List<Resultado> resultados, String tipo) {
    return resultados.stream().filter(r -> tipo.equals(r.caso().tipo())).toList();
  }

  private static long percentil(List<Long> ordenados, int p) {
    if (ordenados.isEmpty()) {
      return 0;
    }
    int i = (int) Math.ceil(p / 100.0 * ordenados.size()) - 1;
    return ordenados.get(Math.max(0, Math.min(i, ordenados.size() - 1)));
  }

  private static String celda(String texto) {
    String limpio = texto.replace("|", "\\|").replace("\n", " ");
    return limpio.length() > 220 ? limpio.substring(0, 220) + "…" : limpio;
  }
}
