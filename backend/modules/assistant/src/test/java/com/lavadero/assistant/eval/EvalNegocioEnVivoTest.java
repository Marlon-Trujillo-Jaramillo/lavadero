package com.lavadero.assistant.eval;

import com.lavadero.assistant.eval.EvaluadorNegocio.Resultado;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Las evals del asistente del negocio (spec 031): {@code scripts/eval-negocio.sh <etiqueta>
 * [--reglas|--langgraph|--agents-sdk]}. En modo grabar usa el servicio Python local y guarda cada
 * respuesta para {@link EvalNegocioGrabadoTest}.
 */
@Tag("eval-en-vivo")
class EvalNegocioEnVivoTest {

  @Test
  void evaluaLosCasosYEscribeElInforme() throws Exception {
    ModoEval modo = ModoEval.desde(System.getProperty("eval.modo", "grabar"));
    String motor = System.getProperty("eval.motor", "langgraph");
    String etiqueta = System.getProperty("eval.etiqueta", "manual");
    double precioEntrada = Double.parseDouble(System.getProperty("eval.precioEntrada", "0.33"));
    double precioSalida = Double.parseDouble(System.getProperty("eval.precioSalida", "0.71"));
    var evaluador = new EvaluadorNegocio(modo, motor);
    List<Resultado> resultados = evaluador.evaluar();
    Path informe =
        ReporteNegocio.escribir(
            Path.of("../../../docs/evals/negocio"),
            LocalDate.now(),
            etiqueta,
            modo,
            modo == ModoEval.REGLAS ? "reglas" : motor,
            precioEntrada,
            precioSalida,
            resultados);
    long ruta = resultados.stream().filter(Resultado::aciertoRuta).count();
    long total = resultados.stream().filter(Resultado::aciertoTotal).count();
    System.out.println(
        "Eval negocio: ruta "
            + ruta
            + "/"
            + resultados.size()
            + ", total "
            + total
            + "/"
            + resultados.size()
            + ", espera por ritmo "
            + evaluador.esperaRitmoMs() / 1000
            + " s");
    System.out.println("Informe: " + informe.toAbsolutePath());
  }
}
