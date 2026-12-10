package com.lavadero.assistant.domain.model;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reparte preguntas entre áreas sin IA y descarta escrituras o consultas de otros asistentes. */
public final class EnrutadorReglasNegocio {

  private static final Pattern AGENDAMIENTO = Pattern.compile("agend(?!a\\b)");
  private static final Pattern AGENDAMIENTO_ACENTUADO =
      Pattern.compile("agendá\\b", Pattern.UNICODE_CHARACTER_CLASS);
  private static final List<String> EXCLUYENTES = List.of("vend", "gast", "precio", "cambia");
  private static final List<String> AGENDA =
      List.of("agenda", "cita", "reserva", "manana", "mnn", "hoy", "ocupad", "turno");
  private static final List<String> INVENTARIO =
      List.of(
          "comprar",
          "compra",
          "insumo",
          "inventario",
          "stock",
          "queda",
          "acaba",
          "bajo",
          "cera",
          "talco");
  private static final List<String> COBROS =
      List.of("factur", "cobrar", "cobro", "pendiente de pago");

  private EnrutadorReglasNegocio() {}

  public static List<AreaNegocio> areas(String pregunta) {
    if (pregunta == null || pregunta.isBlank()) {
      return List.of();
    }
    String minusculas = pregunta.toLowerCase(Locale.ROOT);
    if (AGENDAMIENTO_ACENTUADO.matcher(minusculas).find()) {
      return List.of();
    }
    String normalizada =
        Normalizer.normalize(minusculas, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    if (EXCLUYENTES.stream().anyMatch(normalizada::contains)
        || AGENDAMIENTO.matcher(normalizada).find()) {
      return List.of();
    }
    return Arrays.stream(AreaNegocio.values())
        .filter(area -> contienePalabra(area, normalizada))
        .toList();
  }

  private static boolean contienePalabra(AreaNegocio area, String pregunta) {
    List<String> palabras =
        switch (area) {
          case AGENDA -> AGENDA;
          case INVENTARIO -> INVENTARIO;
          case COBROS -> COBROS;
        };
    return palabras.stream().anyMatch(pregunta::contains);
  }
}
