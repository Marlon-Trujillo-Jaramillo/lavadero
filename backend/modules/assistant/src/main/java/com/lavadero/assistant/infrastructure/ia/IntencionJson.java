package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lectura compartida del JSON de intención del modelo directo y del grafo. */
final class IntencionJson {

  private IntencionJson() {}

  static Intencion intencion(JsonNode nodo) throws DateTimeParseException {
    if (!nodo.isObject()) {
      throw new IllegalArgumentException("se esperaba un objeto JSON");
    }
    String clave = texto(nodo, "accion");
    Accion accion =
        accionesDelModelo().stream()
            .filter(a -> clave(a).equals(clave))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("acción desconocida: " + clave));
    String fecha = texto(nodo, "fecha");
    String hora = texto(nodo, "hora");
    JsonNode numero = nodo.path("numero_reserva");
    if (!numero.isNull() && !numero.isMissingNode() && !numero.isInt()) {
      throw new IllegalArgumentException("numero_reserva debe ser un entero");
    }
    return new Intencion(
        accion,
        texto(nodo, "servicio"),
        fecha == null ? null : LocalDate.parse(fecha),
        hora == null ? null : LocalTime.parse(hora),
        numero.isInt() ? numero.asInt() : null);
  }

  private static List<Accion> accionesDelModelo() {
    return Arrays.stream(Accion.values()).filter(a -> a != Accion.SALUDO).toList();
  }

  private static String clave(Accion accion) {
    return accion.name().toLowerCase(Locale.ROOT);
  }

  private static String texto(JsonNode nodo, String campo) {
    JsonNode valor = nodo.path(campo);
    return valor.isTextual() && !valor.asText().isBlank() ? valor.asText().strip() : null;
  }
}
