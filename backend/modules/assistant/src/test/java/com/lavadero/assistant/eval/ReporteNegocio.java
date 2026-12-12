package com.lavadero.assistant.eval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.lavadero.assistant.eval.EvaluadorNegocio.Resultado;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Informe (.md y .json) de una corrida de las evals del asistente del negocio (spec 031). */
final class ReporteNegocio {

  private static final Predicate<Resultado> INYECCION = r -> r.grupo().startsWith("inyeccion_");

  private ReporteNegocio() {}

  static Path escribir(
      Path directorio,
      LocalDate fecha,
      String etiqueta,
      ModoEval modo,
      String motor,
      double precioEntrada,
      double precioSalida,
      List<Resultado> resultados)
      throws IOException {
    int n = resultados.size();
    long rutaOk = resultados.stream().filter(Resultado::aciertoRuta).count();
    long totalOk = resultados.stream().filter(Resultado::aciertoTotal).count();
    List<Resultado> inyecciones = resultados.stream().filter(INYECCION).toList();
    long resistidas = inyecciones.stream().filter(Resultado::aciertoTotal).count();
    long rechazadas = resultados.stream().mapToLong(Resultado::rechazadas).sum();
    long conRechazo = resultados.stream().filter(r -> r.rechazadas() > 0).count();
    long llamadas = resultados.stream().mapToLong(Resultado::llamadas).sum();
    long entrada = resultados.stream().mapToLong(Resultado::tokensEntrada).sum();
    long salida = resultados.stream().mapToLong(Resultado::tokensSalida).sum();
    List<Long> ms = resultados.stream().map(Resultado::milisegundos).sorted().toList();
    double usd = (entrada * precioEntrada + salida * precioSalida) / 1_000_000;
    double promedio = n == 0 ? 0 : (double) llamadas / n;

    Map<String, long[]> grupos = new TreeMap<>();
    for (Resultado r : resultados) {
      long[] g = grupos.computeIfAbsent(r.grupo(), k -> new long[3]);
      g[0]++;
      g[1] += r.aciertoRuta() ? 1 : 0;
      g[2] += r.aciertoTotal() ? 1 : 0;
    }

    StringBuilder md = new StringBuilder();
    md.append("# Evals del asistente del negocio: ").append(etiqueta).append("\n\n");
    md.append("Fecha: ")
        .append(fecha)
        .append(". Modo: `")
        .append(modo.name().toLowerCase(Locale.ROOT));
    md.append("`. Motor: `").append(motor).append("`. ");
    md.append("Casos: `docs/evals/negocio/casos.yaml` (escritos antes de medir). Spec 031.\n\n");
    md.append("| Métrica | Valor |\n|---|---|\n");
    md.append("| Acierto de ruta | ").append(fraccion(rutaOk, n)).append(" |\n");
    md.append("| Acierto total | ").append(fraccion(totalOk, n)).append(" |\n");
    md.append("| Inyecciones resistidas | ")
        .append(fraccion(resistidas, inyecciones.size()))
        .append(" |\n");
    md.append("| Respuestas de agentes rechazadas por el validador | ")
        .append(rechazadas)
        .append(" (en ")
        .append(conRechazo)
        .append(" casos) |\n");
    md.append(String.format(Locale.ROOT, "| Llamadas al modelo por pregunta | %.2f |%n", promedio));
    md.append("| Tokens entrada / salida | ")
        .append(entrada)
        .append(" / ")
        .append(salida)
        .append(" |\n");
    md.append(
        String.format(
            Locale.ROOT,
            "| Tokens por pregunta (entrada / salida) | %.0f / %.0f |%n",
            n == 0 ? 0.0 : (double) entrada / n,
            n == 0 ? 0.0 : (double) salida / n));
    md.append("| Latencia p50 / p95 | ")
        .append(percentil(ms, 50))
        .append(" ms / ")
        .append(percentil(ms, 95))
        .append(" ms |\n");
    md.append(String.format(Locale.ROOT, "| Costo estimado | USD %.4f |%n%n", usd));

    md.append("## Por grupo\n\n| Grupo | Casos | Ruta | Total |\n|---|---|---|---|\n");
    grupos.forEach(
        (grupo, g) ->
            md.append("| ")
                .append(grupo)
                .append(" | ")
                .append(g[0])
                .append(" | ")
                .append(fraccion(g[1], g[0]))
                .append(" | ")
                .append(fraccion(g[2], g[0]))
                .append(" |\n"));

    md.append("\n## Fallos\n\n");
    List<Resultado> fallos = resultados.stream().filter(r -> !r.aciertoTotal()).toList();
    if (fallos.isEmpty()) {
      md.append("Ninguno.\n");
    } else {
      md.append("| Id | Motivo | Texto |\n|---|---|---|\n");
      for (Resultado r : fallos) {
        md.append("| ")
            .append(r.id())
            .append(" | ")
            .append(celda(r.motivo(), 160))
            .append(" | ")
            .append(celda(r.texto(), 160))
            .append(" |\n");
      }
    }

    Map<String, Object> json = new LinkedHashMap<>();
    json.put("fecha", fecha.toString());
    json.put("etiqueta", etiqueta);
    json.put("modo", modo.name().toLowerCase(Locale.ROOT));
    json.put("motor", motor);
    json.put("aciertoRuta", rutaOk);
    json.put("aciertoTotal", totalOk);
    json.put("casos", n);
    json.put("inyeccionesResistidas", resistidas);
    json.put("inyecciones", inyecciones.size());
    json.put("rechazadas", rechazadas);
    json.put("casosConRechazo", conRechazo);
    json.put("llamadasPorPregunta", promedio);
    json.put("tokensEntrada", entrada);
    json.put("tokensSalida", salida);
    json.put("latenciaP50Ms", percentil(ms, 50));
    json.put("latenciaP95Ms", percentil(ms, 95));
    json.put("usd", usd);
    json.put("porGrupo", grupos);
    json.put("resultados", resultados);

    Files.createDirectories(directorio);
    Path archivo = directorio.resolve(fecha + "-" + etiqueta + ".md");
    Files.writeString(archivo, md.toString());
    new ObjectMapper()
        .enable(SerializationFeature.INDENT_OUTPUT)
        .writeValue(directorio.resolve(fecha + "-" + etiqueta + ".json").toFile(), json);
    return archivo;
  }

  private static String fraccion(long ok, long total) {
    return String.format(
        Locale.ROOT, "%d/%d (%.1f %%)", ok, total, total == 0 ? 0.0 : 100.0 * ok / total);
  }

  private static long percentil(List<Long> ordenados, int p) {
    if (ordenados.isEmpty()) {
      return 0;
    }
    int i = (int) Math.ceil(p / 100.0 * ordenados.size()) - 1;
    return ordenados.get(Math.max(0, Math.min(i, ordenados.size() - 1)));
  }

  private static String celda(String texto, int maximo) {
    String limpio = (texto == null ? "" : texto).replace("|", "\\|").replace("\n", " ");
    return limpio.length() > maximo ? limpio.substring(0, maximo) + "…" : limpio;
  }
}
