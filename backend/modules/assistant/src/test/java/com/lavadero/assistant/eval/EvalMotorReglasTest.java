package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * El set de evaluación solo con el motor de reglas (spec 024): gratis, sin red y determinista.
 * Umbral = acierto medido redondeado hacia abajo al múltiplo de 5 (58 % el 6 dic 2026 → 55 %).
 */
class EvalMotorReglasTest {

  static final double UMBRAL = 0.55;

  @Test
  void elMotorDeReglasNoBajaDelUmbral() throws Exception {
    Path recursos = Path.of("src/test/resources/evals");
    List<CasoEval> casos = CargadorCasosEval.cargar(recursos.resolve("conversaciones.json"));

    List<ResultadoEval> resultados =
        new Evaluador(ModoEval.REGLAS, recursos.resolve("grabaciones")).evaluar(casos);

    long aciertos = resultados.stream().filter(ResultadoEval::acierto).count();
    assertThat((double) aciertos / resultados.size())
        .as("acierto del motor de reglas (%d/%d)", aciertos, resultados.size())
        .isGreaterThanOrEqualTo(UMBRAL);
  }
}
