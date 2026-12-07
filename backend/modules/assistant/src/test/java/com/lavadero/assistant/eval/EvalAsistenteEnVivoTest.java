package com.lavadero.assistant.eval;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("eval-en-vivo")
class EvalAsistenteEnVivoTest {

  @Test
  void evaluaElSetYEscribeElReporte() throws Exception {
    ModoEval modo = ModoEval.desde(System.getProperty("eval.modo", "vivo"));
    String etiqueta = System.getProperty("eval.etiqueta", "manual");
    double precioEntrada = Double.parseDouble(System.getProperty("eval.precioEntrada", "0"));
    double precioSalida = Double.parseDouble(System.getProperty("eval.precioSalida", "0"));
    Path recursos = Path.of("src/test/resources/evals");
    escribir(recursos, "conversaciones.json", modo, etiqueta, precioEntrada, precioSalida);
    if (modo == ModoEval.GRAFO) {
      // Los casos de dos turnos de la confirmación antes de cancelar (spec 027).
      escribir(
          recursos,
          "confirmaciones.json",
          modo,
          etiqueta + "-confirmaciones",
          precioEntrada,
          precioSalida);
    }
  }

  private static void escribir(
      Path recursos,
      String archivo,
      ModoEval modo,
      String etiqueta,
      double precioEntrada,
      double precioSalida)
      throws Exception {
    List<CasoEval> casos = CargadorCasosEval.cargar(recursos.resolve(archivo));
    List<ResultadoEval> resultados =
        new Evaluador(modo, recursos.resolve("grabaciones")).evaluar(casos);
    ReporteEval.Rutas rutas =
        ReporteEval.escribir(
            Path.of("../../../docs/evals/asistente"),
            LocalDate.now(),
            etiqueta,
            modo,
            resultados,
            precioEntrada,
            precioSalida);

    System.out.println("Reporte JSON: " + rutas.json().toAbsolutePath());
    System.out.println("Reporte Markdown: " + rutas.md().toAbsolutePath());
  }
}
