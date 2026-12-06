package com.lavadero.assistant.eval;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ReporteEval {

  private ReporteEval() {}

  static Rutas escribir(
      Path directorio,
      LocalDate fecha,
      String etiqueta,
      ModoEval modo,
      List<ResultadoEval> resultados,
      double precioEntrada,
      double precioSalida)
      throws IOException {
    Files.createDirectories(directorio);
    String base = fecha + "-" + etiqueta;
    Path json = directorio.resolve(base + ".json");
    Path md = directorio.resolve(base + ".md");

    Map<String, Object> detalle = new LinkedHashMap<>();
    detalle.put("fecha", fecha.toString());
    detalle.put("etiqueta", etiqueta);
    detalle.put("modo", modo.name().toLowerCase(Locale.ROOT));
    detalle.put("casos", resultados);
    new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(json.toFile(), detalle);

    long entrada = resultados.stream().mapToLong(ResultadoEval::tokensEntrada).sum();
    long salida = resultados.stream().mapToLong(ResultadoEval::tokensSalida).sum();
    double costo = entrada * precioEntrada / 1_000_000 + salida * precioSalida / 1_000_000;
    long reglas = resultados.stream().filter(r -> r.motor().equals("reglas")).count();

    StringBuilder resumen = new StringBuilder();
    resumen.append("# Evaluación del asistente — ").append(etiqueta).append("\n\n");
    resumen.append("- Fecha: ").append(fecha).append("\n");
    resumen.append("- Modo: ").append(modo.name().toLowerCase(Locale.ROOT)).append("\n");
    resumen.append("- Acierto total: ").append(acierto(resultados)).append("\n");
    resumen.append("- Latencia p50: ").append(percentil(resultados, 0.50)).append(" ms\n");
    resumen.append("- Latencia p95: ").append(percentil(resultados, 0.95)).append(" ms\n");
    resumen.append("- Tokens de entrada: ").append(entrada).append("\n");
    resumen.append("- Tokens de salida: ").append(salida).append("\n");
    resumen.append("- Costo USD: ").append(String.format(Locale.US, "%.6f", costo)).append("\n");
    resumen
        .append("- Motor de reglas: ")
        .append(String.format(Locale.US, "%.1f %%", porcentaje(reglas, resultados.size())))
        .append("\n\n");
    agregarGrupo(resumen, "categoría", agrupar(resultados, true));
    agregarGrupo(resumen, "negocio", agrupar(resultados, false));

    resumen.append("## Fallos\n\n");
    List<ResultadoEval> fallos = resultados.stream().filter(r -> !r.acierto()).toList();
    if (fallos.isEmpty()) {
      resumen.append("Ninguno.\n");
    } else {
      fallos.forEach(
          fallo ->
              resumen
                  .append("- `")
                  .append(fallo.id())
                  .append("`: ")
                  .append(fallo.motivo())
                  .append("\n"));
    }
    Files.writeString(md, resumen.toString());
    return new Rutas(json, md);
  }

  private static void agregarGrupo(
      StringBuilder resumen, String nombre, Map<String, List<ResultadoEval>> grupos) {
    resumen.append("## Acierto por ").append(nombre).append("\n\n");
    resumen.append("| ").append(nombre).append(" | Acierto |\n");
    resumen.append("|---|---|\n");
    grupos.forEach(
        (clave, casos) ->
            resumen.append("| ").append(clave).append(" | ").append(acierto(casos)).append(" |\n"));
    resumen.append("\n");
  }

  private static Map<String, List<ResultadoEval>> agrupar(
      List<ResultadoEval> resultados, boolean porCategoria) {
    Map<String, List<ResultadoEval>> grupos = new LinkedHashMap<>();
    for (ResultadoEval resultado : resultados) {
      String clave = porCategoria ? resultado.categoria() : resultado.negocio();
      grupos.computeIfAbsent(clave, ignored -> new ArrayList<>()).add(resultado);
    }
    return grupos;
  }

  private static String acierto(List<ResultadoEval> resultados) {
    long aciertos = resultados.stream().filter(ResultadoEval::acierto).count();
    return String.format(
        Locale.US,
        "%.1f %% (%d/%d)",
        porcentaje(aciertos, resultados.size()),
        aciertos,
        resultados.size());
  }

  private static double porcentaje(long cantidad, int total) {
    return total == 0 ? 0 : cantidad * 100.0 / total;
  }

  private static long percentil(List<ResultadoEval> resultados, double percentil) {
    if (resultados.isEmpty()) {
      return 0;
    }
    List<Long> latencias =
        resultados.stream()
            .map(ResultadoEval::latenciaMs)
            .sorted(Comparator.naturalOrder())
            .toList();
    int indice = Math.max(0, (int) Math.ceil(percentil * latencias.size()) - 1);
    return latencias.get(indice);
  }

  record Rutas(Path json, Path md) {}
}
