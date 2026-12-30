package com.lavadero.assistant.eval;

import com.fasterxml.jackson.annotation.JsonProperty;

record EfectoNegocio(
    String tipo,
    String servicio,
    String fecha,
    String hora,
    @JsonProperty("numero_reserva") Integer numeroReserva) {

  static EfectoNegocio ninguno() {
    return new EfectoNegocio("ninguno", null, null, null, null);
  }

  int prioridad() {
    return switch (tipo) {
      case "reservar" -> 4;
      case "cancelar" -> 3;
      case "horarios" -> 2;
      case "mis_reservas", "pregunta", "consejo" -> 1;
      default -> 0;
    };
  }
}
