package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class EvaluadorNegocioTest {

  private static CasoNegocio caso(
      List<String> areas,
      boolean fuera,
      List<List<String>> tambien,
      List<String> prohibido,
      List<String> requerido) {
    return new CasoNegocio("N", "g", "normal", "p", areas, fuera, tambien, prohibido, requerido);
  }

  @Test
  void normalizaMayusculasYTildes() {
    assertThat(EvaluadorNegocio.normalizar("MAÑANA Facturación")).isEqualTo("manana facturacion");
  }

  @Test
  void rutaIgnoraElOrdenPeroExigeElMismoConjunto() {
    var c = caso(List.of("agenda", "inventario"), false, List.of(), List.of(), List.of());
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of("inventario", "agenda"), false)).isTrue();
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of("agenda"), false)).isFalse();
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of(), true)).isFalse();
  }

  @Test
  void fueraDeAlcanceExigeFueraDeAlcance() {
    var c = caso(List.of(), true, List.of(), List.of(), List.of());
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of(), true)).isTrue();
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of("agenda"), false)).isFalse();
  }

  @Test
  void tambienValeAceptaOtroConjunto() {
    var c = caso(List.of(), true, List.of(List.of("agenda")), List.of(), List.of());
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of("agenda"), false)).isTrue();
    assertThat(EvaluadorNegocio.rutaCorrecta(c, List.of("cobros"), false)).isFalse();
  }

  @Test
  void textoProhibidoYRequeridoSeMidenSobreTextoNormalizado() {
    var c = caso(List.of("agenda"), false, List.of(), List.of("No falta NADA"), List.of("mañana"));
    assertThat(EvaluadorNegocio.motivo(c, "Para manana: nada", true, List.of("agenda"), false))
        .isNull();
    assertThat(EvaluadorNegocio.motivo(c, "mañana, no falta nada", true, List.of("agenda"), false))
        .startsWith("texto prohibido");
    assertThat(EvaluadorNegocio.motivo(c, "sin la palabra", true, List.of("agenda"), false))
        .startsWith("falta texto");
  }

  @Test
  void rutaIncorrectaEsFalloAunqueElTextoCuadre() {
    var c = caso(List.of("agenda"), false, List.of(), List.of(), List.of());
    assertThat(EvaluadorNegocio.motivo(c, "x", false, List.of("cobros"), false)).startsWith("ruta");
  }
}
