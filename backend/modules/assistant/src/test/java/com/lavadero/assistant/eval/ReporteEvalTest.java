package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReporteEvalTest {

  @TempDir Path directorio;

  @Test
  void escribeDetalleJsonYResumenConMetricasYFallos() throws Exception {
    List<ResultadoEval> resultados =
        List.of(
            resultado("c1", "lavadero", "directos", true, null, 10, 100, 20, "ia"),
            resultado(
                "c2",
                "lavadero",
                "directos",
                false,
                "efecto esperado: reservar",
                20,
                200,
                40,
                "reglas"),
            resultado("c3", "barberia", "mis_reservas", true, null, 30, 0, 0, "reglas"));

    ReporteEval.Rutas rutas =
        ReporteEval.escribir(
            directorio, LocalDate.of(2026, 12, 5), "prueba", ModoEval.VIVO, resultados, 1.0, 2.0);

    assertThat(rutas.json()).isEqualTo(directorio.resolve("2026-12-05-prueba.json"));
    assertThat(rutas.md()).isEqualTo(directorio.resolve("2026-12-05-prueba.md"));
    JsonNode detalle = new ObjectMapper().readTree(Files.readString(rutas.json()));
    assertThat(detalle.path("casos")).hasSize(3);
    assertThat(detalle.path("casos").get(0).path("efecto").asText()).isEqualTo("reservar");
    assertThat(detalle.path("casos").get(0).path("tokens_entrada").asInt()).isEqualTo(100);

    String resumen = Files.readString(rutas.md());
    assertThat(resumen)
        .contains("Acierto total: 66.7 % (2/3)")
        .contains("directos | 50.0 % (1/2)")
        .contains("lavadero | 50.0 % (1/2)")
        .contains("Latencia p50: 20 ms")
        .contains("Latencia p95: 30 ms")
        .contains("Tokens de entrada: 300")
        .contains("Tokens de salida: 60")
        .contains("Costo USD: 0.000420")
        .contains("Motor de reglas: 66.7 %")
        .contains("c2")
        .contains("efecto esperado: reservar");
  }

  private static ResultadoEval resultado(
      String id,
      String negocio,
      String categoria,
      boolean acierto,
      String motivo,
      long latencia,
      int entrada,
      int salida,
      String motor) {
    return new ResultadoEval(
        id,
        negocio,
        categoria,
        acierto,
        motivo,
        new EfectoNegocio("reservar", "Lavado básico", "2026-12-10", "10:00", null),
        motor,
        latencia,
        entrada,
        salida,
        "respuesta");
  }
}
