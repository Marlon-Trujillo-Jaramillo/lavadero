package com.lavadero.identity.domain.model;

import java.util.regex.Pattern;

/**
 * Celular de contacto de un cliente, ya normalizado: o bien 10 dígitos que empiezan por 3 (celular
 * colombiano, sin indicativo) o bien "+" seguido de 11 a 15 dígitos (internacional, con el
 * indicativo del país). Mismo criterio que {@code AvisosWhatsapp.normalizarTelefono} en
 * lavadero_core, que es quien arma el enlace {@code wa.me}.
 */
public record TelefonoCelular(String valor) {

  private static final Pattern NACIONAL = Pattern.compile("^3\\d{9}$");
  private static final Pattern INTERNACIONAL = Pattern.compile("^\\+\\d{11,15}$");

  public TelefonoCelular {
    if (valor == null
        || !(NACIONAL.matcher(valor).matches() || INTERNACIONAL.matcher(valor).matches())) {
      throw new IllegalArgumentException(
          "El celular debe tener 10 dígitos y empezar por 3 (ej. 3001234567), "
              + "o ser internacional con + y el indicativo");
    }
  }

  /** Quita espacios, guiones y paréntesis que escribió el usuario y valida el resultado. */
  public static TelefonoCelular de(String texto) {
    String normalizado = texto == null ? null : texto.replaceAll("[\\s\\-().]", "");
    return new TelefonoCelular(normalizado);
  }

  @Override
  public String toString() {
    return valor;
  }
}
