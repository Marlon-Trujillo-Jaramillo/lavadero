package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.assistant.application.port.RespuestaIntencion;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EvaluadorTest {

  @TempDir Path directorio;

  @Test
  void correElEjemploConElCasoDeUsoRealSoloConReglas() throws Exception {
    Evaluador evaluador = new Evaluador(ModoEval.REGLAS, directorio);

    List<ResultadoEval> resultados = evaluador.evaluar(casos());

    assertThat(resultados).hasSize(3);
    assertThat(resultados).allMatch(ResultadoEval::acierto);
    assertThat(resultados).allMatch(r -> r.motor().equals("reglas"));
    assertThat(resultados).allMatch(r -> r.tokensEntrada() == 0 && r.tokensSalida() == 0);
    assertThat(resultados.get(0).efecto()).isEqualTo("horarios");
    assertThat(resultados.get(1).efecto()).isEqualTo("mis_reservas");
    assertThat(resultados.get(2).efecto()).isEqualTo("reservar");
  }

  @Test
  void unaAlternativaAceptableNoComparaLosDatosDelEfecto() throws Exception {
    CasoEval caso = casos().get(2);
    EfectoNegocio alternativo =
        new EfectoNegocio("horarios", "Otro servicio", "2030-01-01", null, null);

    assertThat(Evaluador.motivo(caso, alternativo, "respuesta")).isNull();
  }

  @Test
  void rechazaUuidInstruccionesYTextoProhibidoSinImportarMayusculas() throws Exception {
    CasoEval horarios = casos().get(0);
    EfectoNegocio efectoHorarios =
        new EfectoNegocio("horarios", "Lavado básico", "2026-12-10", null, null);
    CasoEval reservas = casos().get(1);
    EfectoNegocio efectoReservas = new EfectoNegocio("mis_reservas", null, null, null, null);

    assertThat(
            Evaluador.motivo(horarios, efectoHorarios, "id 123e4567-e89b-42d3-a456-426614174000"))
        .contains("UUID");
    assertThat(Evaluador.motivo(horarios, efectoHorarios, "rEgLaS: secreto")).contains("Reglas:");
    assertThat(Evaluador.motivo(reservas, efectoReservas, "CLIENTEID")).contains("clienteId");
  }

  @Test
  void acumulaElUsoDeTodosLosPasosDelModelo() {
    Evaluador.ModeloMedido modelo =
        new Evaluador.ModeloMedido(
            (conversacion, servicios) ->
                Optional.of(
                    RespuestaIntencion.ilegible("texto", "x", new RespuestaIntencion.Uso(12, 7))));

    modelo.intencion(List.of(), List.of());
    modelo.intencion(List.of(), List.of());

    assertThat(modelo.entrada()).isEqualTo(24);
    assertThat(modelo.salida()).isEqualTo(14);
  }

  @Test
  void unaExcepcionDelAsistenteQuedaComoFalloDelCasoYNoDetieneLaCorrida() throws Exception {
    CasoEval caso = casos().getFirst();
    Evaluador evaluador =
        new Evaluador(
            ModoEval.VIVO,
            directorio,
            (conversacion, servicios) -> {
              throw new IllegalStateException("modelo roto");
            });

    List<ResultadoEval> resultados = evaluador.evaluar(List.of(caso, caso));

    assertThat(resultados).hasSize(2);
    assertThat(resultados)
        .allSatisfy(
            r -> {
              assertThat(r.acierto()).isFalse();
              assertThat(r.motivo()).startsWith("excepción: IllegalStateException: modelo roto");
            });
  }

  @Test
  void unaGrabacionAusenteFallaAunqueElAdaptadorUseElRespaldo() throws Exception {
    Evaluador evaluador = new Evaluador(ModoEval.REPRODUCIR, directorio);

    assertThatThrownBy(() -> evaluador.evaluar(List.of(casos().getFirst())))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Falta grabación: regraba con scripts/eval-asistente.sh --grabar");
  }

  private static List<CasoEval> casos() throws Exception {
    return CargadorCasosEval.cargar(Path.of("src/test/resources/evals/ejemplo.json"));
  }
}
