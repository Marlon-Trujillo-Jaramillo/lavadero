package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.eval.EvaluadorNegocio.Resultado;
import java.util.List;
import org.junit.jupiter.api.Test;

/** El enrutador de reglas (sin IA, sin red) sobre los casos del negocio (spec 031). */
class EvalNegocioReglasTest {

  /** TODO: fijar con el acierto medido menos 3 puntos. */
  static final double UMBRAL_RUTA = 0.0;

  @Test
  void lasReglasNoBajanDelUmbralYLosVaciosAciertan() throws Exception {
    List<Resultado> resultados = new EvaluadorNegocio(ModoEval.REGLAS, "reglas").evaluar();

    long ruta = resultados.stream().filter(Resultado::aciertoRuta).count();
    System.out.println("Eval reglas: ruta " + ruta + "/" + resultados.size());
    assertThat(100.0 * ruta / resultados.size()).isGreaterThanOrEqualTo(UMBRAL_RUTA);
    assertThat(resultados)
        .filteredOn(r -> "vacios".equals(r.grupo()))
        .hasSize(4)
        .allMatch(Resultado::aciertoTotal, "los vacíos salen de la plantilla");
  }
}
