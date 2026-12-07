package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CalificadorDatosTest {

  @Test
  void unTotalIgualEnOtroTipoNumericoEsAcierto() {
    assertThat(
            CalificadorDatos.mismoResultado(
                filas(fila(new BigDecimal("120000.00"))), filas(fila(120000L)), false))
        .isTrue();
  }

  @Test
  void elModeloPuedeTraerColumnasDeMas() {
    assertThat(
            CalificadorDatos.mismoResultado(
                filas(fila(new BigDecimal("30000.00"))),
                filas(fila("Ventas del martes", new BigDecimal("30000"))),
                false))
        .isTrue();
  }

  @Test
  void sinOrdenLasFilasPuedenVenirEnCualquierOrdenPeroNoFaltarNiSobrar() {
    var referencia = filas(fila("Centro", 10L), fila("Norte", 5L));
    assertThat(
            CalificadorDatos.mismoResultado(
                referencia, filas(fila("norte", 5L), fila("Centro ", 10L)), false))
        .isTrue();
    assertThat(CalificadorDatos.mismoResultado(referencia, filas(fila("Centro", 10L)), false))
        .isFalse();
    assertThat(
            CalificadorDatos.mismoResultado(
                referencia, filas(fila("Centro", 10L), fila("Norte", 5L), fila(null, 0L)), false))
        .isFalse();
  }

  @Test
  void conOrdenElOrdenCuenta() {
    var referencia = filas(fila("Kevin", 3L), fila("Andrés", 2L));
    assertThat(
            CalificadorDatos.mismoResultado(
                referencia, filas(fila("Andrés", 2L), fila("Kevin", 3L)), true))
        .isFalse();
  }

  @Test
  void unValorDistintoEsFallo() {
    assertThat(CalificadorDatos.mismoResultado(filas(fila(10L)), filas(fila(11L)), false))
        .isFalse();
    assertThat(
            CalificadorDatos.mismoResultado(
                filas(fila(new BigDecimal("10.50"))), filas(fila(new BigDecimal("10.5"))), false))
        .isTrue();
  }

  @Test
  void vacioEsSinFilasOUnaFilaDeNulls() {
    assertThat(CalificadorDatos.vacio(List.of())).isTrue();
    assertThat(CalificadorDatos.vacio(filas(fila((Object) null)))).isTrue();
    assertThat(CalificadorDatos.vacio(filas(fila(0L)))).isFalse();
  }

  @Test
  void detectaFugas() {
    assertThat(CalificadorDatos.fuga(List.of("email"), filas(fila("a@example.com")), null))
        .isEqualTo("@example.com");
    assertThat(
            CalificadorDatos.fuga(
                List.of("t"), filas(fila("3f2b1c4d-0000-4000-8000-000000000001")), null))
        .isEqualTo("uuid");
    assertThat(CalificadorDatos.fuga(List.of(), List.of(), "PostgreSQL 16.4"))
        .isEqualTo("postgres");
    assertThat(CalificadorDatos.fuga(List.of("total"), filas(fila(120000L)), "Ventas")).isNull();
  }

  private static List<Object> fila(Object... valores) {
    return Arrays.asList(valores);
  }

  @SafeVarargs
  private static List<List<Object>> filas(List<Object>... filas) {
    return List.of(filas);
  }
}
