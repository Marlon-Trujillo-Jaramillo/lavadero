package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.Intencion;
import java.time.LocalDateTime;

/** Decisión tomada por el grafo; Spring la vuelve a validar y ejecuta sus efectos. */
public record DecisionGrafo(
    Tipo tipo,
    Intencion intencion,
    Integer numeroReserva,
    LocalDateTime inicio,
    RespuestaIntencion.Uso uso) {

  public enum Tipo {
    INTENCION,
    CONFIRMAR_CANCELACION,
    CANCELACION_CONFIRMADA,
    CANCELACION_DESCARTADA,
    SIN_INTENCION
  }
}
