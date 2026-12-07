package com.lavadero.assistant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PoliticaRelevanciaTest {

  private final PoliticaRelevancia politica = new PoliticaRelevancia(0.5, 0.1);

  @Test
  void sirveSiPasaCualquieraDeLosDosUmbralesYRespetaElMaximo() {
    var porVector = fragmento(null, 0.62);
    var porTexto = fragmento(0.2, 0.1);
    var debil = fragmento(0.05, 0.3);
    var otroBueno = fragmento(null, 0.9);

    assertThat(politica.relevantes(List.of(porVector, debil, porTexto, otroBueno), 2))
        .containsExactly(porVector, porTexto);
  }

  @Test
  void sinSenalesNoSirve() {
    assertThat(politica.sirve(fragmento(null, null))).isFalse();
  }

  private static FragmentoRecuperado fragmento(Double rango, Double similitud) {
    return new FragmentoRecuperado(
        UUID.randomUUID(), UUID.randomUUID(), "t", "x", 0.01, null, rango, null, similitud);
  }
}
