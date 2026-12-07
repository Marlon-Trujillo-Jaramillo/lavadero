package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.port.RedactorRespuestas;
import com.lavadero.assistant.application.port.RedactorRespuestas.RespuestaConCitas;
import com.lavadero.assistant.application.usecase.BuscarConocimientoUseCase;
import com.lavadero.assistant.application.usecase.RespondedorPreguntas;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RespondedorPreguntasTest {

  private static final String PREGUNTA = "¿Puedo cancelar sin costo?";
  private static final FragmentoRecuperado CANCELACION =
      fragmento("Política de cancelación", "Cancela gratis hasta 2 horas antes.");
  private static final FragmentoRecuperado PAGOS =
      fragmento("Medios de pago", "Recibimos Nequi y tarjeta.");

  private final BuscarConocimientoUseCase buscar = mock(BuscarConocimientoUseCase.class);
  private final RedactorRespuestas redactor = mock(RedactorRespuestas.class);
  private final RespondedorPreguntas respondedor = new RespondedorPreguntas(buscar, redactor);

  @Test
  void respondeConElTextoDelModeloYElTituloDeLasFuentesQueCito() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of(CANCELACION, PAGOS));
    when(redactor.redactar(eq(PREGUNTA), anyList(), anyList()))
        .thenReturn(Optional.of(new RespuestaConCitas("Sí, hasta 2 horas antes.", List.of(1))));

    assertThat(respondedor.responder(PREGUNTA, true))
        .isEqualTo("Sí, hasta 2 horas antes.\n\nFuente: Política de cancelación");
  }

  @Test
  void unaCitaInventadaSeCorrigeUnaVezYSiNoSeRespondeConElFragmento() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of(CANCELACION));
    when(redactor.redactar(eq(PREGUNTA), anyList(), anyList()))
        .thenReturn(Optional.of(new RespuestaConCitas("Todo es gratis.", List.of(7))));

    String respuesta = respondedor.responder(PREGUNTA, true);

    assertThat(respuesta)
        .isEqualTo("Según «Política de cancelación»: Cancela gratis hasta 2 horas antes.");
    verify(redactor)
        .redactar(
            eq(PREGUNTA), anyList(), eq(List.of("Las fuentes deben ser números entre 1 y 1.")));
    verify(redactor, times(2)).redactar(any(), anyList(), anyList());
  }

  @Test
  void siElModeloDiceQueNingunFragmentoRespondeSeAbstiene() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of(PAGOS));
    when(redactor.redactar(eq(PREGUNTA), anyList(), anyList()))
        .thenReturn(Optional.of(new RespuestaConCitas("No sé.", List.of())));

    assertThat(respondedor.responder(PREGUNTA, true)).startsWith("No tengo esa información");
    verify(redactor, times(1)).redactar(any(), anyList(), anyList());
  }

  @Test
  void unaRespuestaDemasiadoLargaEsUnError() {
    assertThat(
            RespondedorPreguntasErrores.de(new RespuestaConCitas("x".repeat(601), List.of(1)), 3))
        .containsExactly("La respuesta pasa de 600 caracteres.");
  }

  @Test
  void sinIaRespondeConElMejorFragmentoSinLlamarAlModelo() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of(CANCELACION, PAGOS));

    assertThat(respondedor.responder(PREGUNTA, false))
        .isEqualTo("Según «Política de cancelación»: Cancela gratis hasta 2 horas antes.");
    verify(redactor, never()).redactar(any(), anyList(), anyList());
  }

  @Test
  void siNadaSirveSeAbstieneSinLlamarAlModelo() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of());

    assertThat(respondedor.responder(PREGUNTA, true)).startsWith("No tengo esa información");
    verify(redactor, never()).redactar(any(), anyList(), anyList());
  }

  @Test
  void siElModeloNoRespondeSeUsaElFragmento() {
    when(buscar.execute(PREGUNTA)).thenReturn(List.of(CANCELACION));
    when(redactor.redactar(any(), anyList(), anyList())).thenReturn(Optional.empty());

    assertThat(respondedor.responder(PREGUNTA, true)).startsWith("Según «Política de cancelación»");
  }

  private static FragmentoRecuperado fragmento(String titulo, String texto) {
    return new FragmentoRecuperado(
        UUID.randomUUID(), UUID.randomUUID(), titulo, texto, 0.03, 1, 0.5, 1, 0.8);
  }
}
