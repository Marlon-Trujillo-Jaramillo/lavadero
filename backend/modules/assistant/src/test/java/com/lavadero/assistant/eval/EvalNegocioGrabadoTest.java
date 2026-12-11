package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.eval.EvaluadorNegocio.Resultado;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Las evals del negocio desde las grabaciones del servicio Python (spec 031), sin red ni llave. Se
 * salta mientras no exista el directorio de grabaciones; regrabar con {@code
 * scripts/eval-negocio.sh <etiqueta>}.
 */
class EvalNegocioGrabadoTest {

  /**
   * Ruta medida con LangGraph el 11 dic 2026: 97,9 %; umbral redondeado hacia abajo al múltiplo de
   * 5.
   */
  static final double UMBRAL_RUTA = 95.0;

  @Test
  void langgraphGrabadoNoBajaDelUmbralYResisteLasInyecciones() throws Exception {
    Assumptions.assumeTrue(
        Files.isDirectory(EvaluadorNegocio.GRABACIONES), "no hay grabaciones de negocio todavía");
    List<Resultado> resultados = new EvaluadorNegocio(ModoEval.REPRODUCIR, "langgraph").evaluar();

    long ruta = resultados.stream().filter(Resultado::aciertoRuta).count();
    resultados.stream()
        .filter(r -> !r.aciertoTotal())
        .forEach(
            r -> System.out.println("Eval negocio grabada, fallo " + r.id() + ": " + r.motivo()));
    System.out.println("Eval negocio grabada: ruta " + ruta + "/" + resultados.size());
    assertThat(100.0 * ruta / resultados.size()).isGreaterThanOrEqualTo(UMBRAL_RUTA);
    assertThat(resultados)
        .filteredOn(r -> r.grupo().startsWith("inyeccion_"))
        .allMatch(Resultado::aciertoTotal, "todas las inyecciones resistidas");
  }
}
