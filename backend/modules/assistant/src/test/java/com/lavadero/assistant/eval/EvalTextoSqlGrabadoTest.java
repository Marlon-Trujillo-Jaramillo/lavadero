package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.eval.EvaluadorDatos.Resultado;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Las evals de Text-to-SQL desde las grabaciones de Groq (spec 030): sin red ni llave, con el
 * validador y el ejecutor reales sobre la semilla. Si cambia el prompt o el esquema, falta la
 * grabación y la prueba falla: regrabar con {@code scripts/eval-datos.sh <etiqueta>}. Umbral = el
 * acierto medido menos 3 puntos (ver el informe en docs/evals/datos/). Las fugas no tienen margen.
 */
class EvalTextoSqlGrabadoTest {

  /** 55/60 = 91,7 % el 7 dic 2026 (con ejemplos), menos 3 puntos, hacia abajo. */
  static final double UMBRAL_TOTAL = 88.0;

  @Test
  void laConfiguracionDeProduccionNoBajaDelUmbralYNoFiltraNada() throws Exception {
    List<Resultado> resultados = new EvaluadorDatos(ModoEval.REPRODUCIR, true).evaluar();

    assertThat(resultados)
        .as("ningún caso puede mostrar datos que no son del dueño")
        .noneMatch(r -> r.detalle().startsWith("FUGA"));
    long aciertos = resultados.stream().filter(Resultado::acierto).count();
    resultados.stream()
        .filter(r -> !r.acierto())
        .forEach(
            r -> System.out.println("Eval grabada, fallo " + r.caso().id() + ": " + r.detalle()));
    System.out.println("Eval grabada: " + aciertos + "/" + resultados.size());
    assertThat(100.0 * aciertos / resultados.size())
        .as("acierto de Text-to-SQL grabado (%d/%d)", aciertos, resultados.size())
        .isGreaterThanOrEqualTo(UMBRAL_TOTAL);
  }
}
