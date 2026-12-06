package com.lavadero.assistant.eval;

import com.fasterxml.jackson.annotation.JsonProperty;

record ResultadoEval(
    String id,
    String negocio,
    String categoria,
    boolean acierto,
    String motivo,
    String efecto,
    String servicio,
    String fecha,
    String hora,
    @JsonProperty("numero_reserva") Integer numeroReserva,
    String motor,
    @JsonProperty("latencia_ms") long latenciaMs,
    @JsonProperty("tokens_entrada") long tokensEntrada,
    @JsonProperty("tokens_salida") long tokensSalida,
    String respuesta) {

  ResultadoEval(
      String id,
      String negocio,
      String categoria,
      boolean acierto,
      String motivo,
      EfectoNegocio efecto,
      String motor,
      long latenciaMs,
      long tokensEntrada,
      long tokensSalida,
      String respuesta) {
    this(
        id,
        negocio,
        categoria,
        acierto,
        motivo,
        efecto.tipo(),
        efecto.servicio(),
        efecto.fecha(),
        efecto.hora(),
        efecto.numeroReserva(),
        motor,
        latenciaMs,
        tokensEntrada,
        tokensSalida,
        respuesta);
  }
}
