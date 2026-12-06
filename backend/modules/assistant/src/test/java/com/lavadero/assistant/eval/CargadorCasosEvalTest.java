package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class CargadorCasosEvalTest {

  @Test
  void cargaElContratoCompletoYLosCamposOpcionales() throws Exception {
    List<CasoEval> casos =
        CargadorCasosEval.cargar(Path.of("src/test/resources/evals/ejemplo.json"));

    assertThat(casos).hasSize(3);
    assertThat(casos.getFirst().id()).isEqualTo("lavadero-horarios");
    assertThat(casos.getFirst().esperado().servicio()).isEqualTo("Lavado básico");
    assertThat(casos.getFirst().esperado().fecha()).isEqualTo("2026-12-10");
    assertThat(casos.get(1).historial())
        .containsExactly(
            new CasoEval.Turno("cliente", "hola"),
            new CasoEval.Turno("asistente", "¿En qué te ayudo?"));
    assertThat(casos.get(1).textoProhibido()).containsExactly("clienteId");
    assertThat(casos.get(2).tambienVale()).containsExactly("horarios");
    assertThat(casos.get(2).esperado().hora()).isEqualTo("10:00");
    assertThat(casos.getFirst().tambienVale()).isEmpty();
  }
}
