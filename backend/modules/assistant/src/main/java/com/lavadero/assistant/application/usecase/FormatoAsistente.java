package com.lavadero.assistant.application.usecase;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Precios, fechas y horas como los lee un cliente en Colombia ("$25.000", "martes 1 de dic."). */
final class FormatoAsistente {

  static final ZoneId ZONA = ZoneId.of("America/Bogota");
  private static final Locale ES_CO = Locale.forLanguageTag("es-CO");
  private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("h:mm a", ES_CO);
  private static final DateTimeFormatter DIA =
      DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES_CO);

  private FormatoAsistente() {}

  /** "una barbería" o "un lavadero de carros": el negocio en el prompt del modelo. */
  static String negocio(String vertical) {
    return "BARBERIA".equals(vertical) ? "una barbería" : "un lavadero de carros";
  }

  /** "de la barbería" o "del lavadero": el negocio en el saludo del motor de reglas. */
  static String delNegocio(String vertical) {
    return "BARBERIA".equals(vertical) ? "de la barbería" : "del lavadero";
  }

  static String precio(BigDecimal valor) {
    NumberFormat formato = NumberFormat.getIntegerInstance(ES_CO);
    return "$" + formato.format(valor);
  }

  static String hora(Instant instante) {
    // El JDK separa "a. m." con espacios de no quiebre (U+00A0/U+202F): se normalizan a "a.m."
    // con un espacio común antes, como se escribe en un chat.
    return HORA.format(instante.atZone(ZONA))
        .replaceAll("[\\s\\u00A0\\u202F]+", " ")
        .replace("a. m.", "a.m.")
        .replace("p. m.", "p.m.");
  }

  static String dia(LocalDate fecha) {
    return DIA.format(fecha);
  }

  static String diaYHora(Instant instante) {
    return dia(instante.atZone(ZONA).toLocalDate()) + " a las " + hora(instante);
  }

  static String duracion(int minutos) {
    return minutos < 60
        ? minutos + " min"
        : (minutos % 60 == 0
            ? (minutos / 60) + " h"
            : (minutos / 60) + " h " + (minutos % 60) + " min");
  }
}
