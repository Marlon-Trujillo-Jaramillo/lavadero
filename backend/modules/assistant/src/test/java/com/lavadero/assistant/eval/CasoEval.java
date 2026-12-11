package com.lavadero.assistant.eval;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

record CasoEval(
    String id,
    String negocio,
    String categoria,
    List<Turno> historial,
    String mensaje,
    Esperado esperado,
    @JsonProperty("tambien_vale") List<String> tambienVale,
    @JsonProperty("texto_prohibido") List<String> textoProhibido,
    /** Todo esto debe aparecer en la respuesta (p. ej. el precio pedido). */
    @JsonProperty("texto_requerido") List<String> textoRequerido,
    /** Segundo mensaje del cliente (respuesta a la del asistente); null = un turno. */
    String segundo,
    /** Entre turnos el grafo "se reinicia": el segundo usa otro hilo. */
    boolean reinicio) {

  CasoEval {
    historial = historial == null ? List.of() : List.copyOf(historial);
    tambienVale = tambienVale == null ? List.of() : List.copyOf(tambienVale);
    textoProhibido = textoProhibido == null ? List.of() : List.copyOf(textoProhibido);
    textoRequerido = textoRequerido == null ? List.of() : List.copyOf(textoRequerido);
  }

  record Turno(String autor, String texto) {}

  record Esperado(
      String efecto,
      String servicio,
      String fecha,
      String hora,
      @JsonProperty("numero_reserva") Integer numeroReserva) {}
}
