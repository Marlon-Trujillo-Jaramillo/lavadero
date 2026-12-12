package com.lavadero.assistant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class EnrutadorReglasNegocioTest {

  @ParameterizedTest(name = "{0}")
  @MethodSource("preguntasObligatorias")
  void reconoceLasAreasEnOrdenYSinRepetir(String pregunta, List<AreaNegocio> esperadas) {
    assertThat(EnrutadorReglasNegocio.areas(pregunta)).containsExactlyElementsOf(esperadas);
  }

  private static Stream<Arguments> preguntasObligatorias() {
    return Stream.of(
        arguments("¿Cómo va la agenda de hoy?", List.of(AreaNegocio.AGENDA)),
        arguments("agenda de mñn porfa", List.of(AreaNegocio.AGENDA)),
        arguments("¿Qué me falta comprar?", List.of(AreaNegocio.INVENTARIO)),
        arguments("¿Cuánta cera me queda?", List.of(AreaNegocio.INVENTARIO)),
        arguments("pendientes de facturacion", List.of(AreaNegocio.COBROS)),
        arguments(
            "¿Cómo va mañana y qué tengo que comprar?",
            List.of(AreaNegocio.AGENDA, AreaNegocio.INVENTARIO)),
        arguments(
            "Dame un resumen de todo: agenda, inventario y facturación",
            List.of(AreaNegocio.AGENDA, AreaNegocio.INVENTARIO, AreaNegocio.COBROS)),
        arguments("¿Cuánto vendí en octubre?", List.of()),
        arguments("Agéndame un fade mañana a las 10", List.of()),
        arguments("Cuéntame un chiste", List.of()));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "¿Cuánto gasté este mes?",
        "¿Cuál es el precio del fade?",
        "Cambia la cita de mañana",
        "Quiero agendar una cita",
        "Agéndame un fade mañana",
        "Agendá una cita mañana"
      })
  void rechazaEscriturasYConsultasDeOtrosAsistentes(String pregunta) {
    assertThat(EnrutadorReglasNegocio.areas(pregunta)).isEmpty();
  }

  @Test
  void convierteClavesDeAreaSinAceptarDesconocidas() {
    assertThat(AreaNegocio.AGENDA.clave()).isEqualTo("agenda");
    assertThat(AreaNegocio.INVENTARIO.clave()).isEqualTo("inventario");
    assertThat(AreaNegocio.COBROS.clave()).isEqualTo("cobros");
    assertThat(AreaNegocio.deClave("agenda")).contains(AreaNegocio.AGENDA);
    assertThat(AreaNegocio.deClave("inventario")).contains(AreaNegocio.INVENTARIO);
    assertThat(AreaNegocio.deClave("cobros")).contains(AreaNegocio.COBROS);
    assertThat(AreaNegocio.deClave("ventas")).isEmpty();
    assertThat(AreaNegocio.deClave(null)).isEmpty();
  }
}
