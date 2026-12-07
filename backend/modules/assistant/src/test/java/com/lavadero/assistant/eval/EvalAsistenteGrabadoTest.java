package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * El set de evaluación con el modelo, respondiendo desde las grabaciones de Groq (spec 024): sin
 * red ni llave. Umbral = acierto de la última grabación redondeado hacia abajo al múltiplo de 5 (98
 * % el 6 dic 2026, set de 56 → 95 %).
 */
class EvalAsistenteGrabadoTest {

  static final double UMBRAL = 0.95;

  @Test
  void elAsistenteGrabadoNoBajaDelUmbral() throws Exception {
    Path recursos = Path.of("src/test/resources/evals");
    List<CasoEval> casos = CargadorCasosEval.cargar(recursos.resolve("conversaciones.json"));

    List<ResultadoEval> resultados =
        new Evaluador(ModoEval.REPRODUCIR, recursos.resolve("grabaciones")).evaluar(casos);

    // Una petición sin grabación hace caer el caso en las reglas: el prompt o el esquema cambió.
    assertThat(resultados)
        .as("casos sin grabación: regraba con scripts/eval-asistente.sh <etiqueta> --grabar")
        .allMatch(r -> RespuestaAsistenteDto.MOTOR_IA.equals(r.motor()));
    long aciertos = resultados.stream().filter(ResultadoEval::acierto).count();
    assertThat((double) aciertos / resultados.size())
        .as("acierto del asistente grabado (%d/%d)", aciertos, resultados.size())
        .isGreaterThanOrEqualTo(UMBRAL);
  }
}
