package com.lavadero.assistant.eval;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Las evals de Text-to-SQL contra Groq (spec 030): {@code scripts/eval-datos.sh <etiqueta>
 * [--sin-ejemplos]}. Graba cada respuesta para {@link EvalTextoSqlGrabadoTest}.
 */
@Tag("eval-en-vivo")
class EvalTextoSqlEnVivoTest {

  @Test
  void evaluaLosCasosYEscribeElInforme() throws Exception {
    ModoEval modo = ModoEval.desde(System.getProperty("eval.modo", "grabar"));
    boolean conEjemplos = Boolean.parseBoolean(System.getProperty("eval.ejemplos", "true"));
    String etiqueta = System.getProperty("eval.etiqueta", "manual");
    List<EvaluadorDatos.Resultado> resultados = new EvaluadorDatos(modo, conEjemplos).evaluar();
    Path informe =
        ReporteDatos.escribir(
            Path.of("../../../docs/evals/datos"),
            LocalDate.now(),
            etiqueta,
            "openai/gpt-oss-120b",
            conEjemplos,
            resultados);
    System.out.println("Informe: " + informe.toAbsolutePath());
  }
}
