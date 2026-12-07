package com.lavadero.assistant.domain.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parte un documento en fragmentos para buscarlos (spec 029). El modelo de embeddings lee solo 128
 * tokens, así que ningún fragmento pasa de {@value #PALABRAS_MAX} palabras: cada párrafo es un
 * fragmento; uno más largo se parte por oraciones, y una oración más larga, en bloques de palabras.
 */
public final class Fragmentador {

  public static final int PALABRAS_MAX = 90;

  private static final Pattern PARRAFOS = Pattern.compile("\\n\\s*\\n");
  private static final Pattern ORACIONES = Pattern.compile("(?<=[.!?])\\s+");
  private static final Pattern ESPACIOS = Pattern.compile("\\s+");

  public List<String> fragmentar(String contenido) {
    List<String> fragmentos = new ArrayList<>();
    for (String parrafo : PARRAFOS.split(contenido == null ? "" : contenido)) {
      String limpio = ESPACIOS.matcher(parrafo).replaceAll(" ").strip();
      if (limpio.isEmpty()) {
        continue;
      }
      if (palabras(limpio) <= PALABRAS_MAX) {
        fragmentos.add(limpio);
      } else {
        fragmentos.addAll(partir(limpio));
      }
    }
    return fragmentos;
  }

  /** Junta oraciones mientras quepan; una oración que sola no cabe se parte por palabras. */
  private static List<String> partir(String parrafo) {
    List<String> partes = new ArrayList<>();
    StringBuilder actual = new StringBuilder();
    for (String oracion : ORACIONES.split(parrafo)) {
      if (palabras(oracion) > PALABRAS_MAX) {
        cerrar(actual, partes);
        partes.addAll(bloques(oracion));
      } else if (palabras(actual + " " + oracion) > PALABRAS_MAX) {
        cerrar(actual, partes);
        actual.append(oracion);
      } else {
        actual.append(actual.isEmpty() ? "" : " ").append(oracion);
      }
    }
    cerrar(actual, partes);
    return partes;
  }

  private static List<String> bloques(String oracion) {
    String[] palabras = oracion.split(" ");
    List<String> bloques = new ArrayList<>();
    for (int i = 0; i < palabras.length; i += PALABRAS_MAX) {
      bloques.add(
          String.join(
              " ", Arrays.copyOfRange(palabras, i, Math.min(i + PALABRAS_MAX, palabras.length))));
    }
    return bloques;
  }

  private static void cerrar(StringBuilder actual, List<String> partes) {
    if (!actual.isEmpty()) {
      partes.add(actual.toString());
      actual.setLength(0);
    }
  }

  /**
   * El texto que se convierte en vector: con el título, para que el fragmento no pierda contexto.
   */
  public static String paraVector(String titulo, String texto) {
    return titulo + ": " + texto;
  }

  public static int palabras(String texto) {
    String limpio = texto.strip();
    return limpio.isEmpty() ? 0 : ESPACIOS.split(limpio).length;
  }
}
