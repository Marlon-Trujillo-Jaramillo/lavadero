package com.lavadero.assistant.application.port;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasoModeloTest {

  @Test
  void convierteElUsoNuloEnNinguno() {
    PasoModelo paso = new PasoModelo("respuesta", null, null);

    assertThat(paso.uso()).isEqualTo(PasoModelo.Uso.NINGUNO);
    assertThat(paso.llamadas()).isEmpty();
  }
}
