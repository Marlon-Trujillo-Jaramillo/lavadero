package com.lavadero.invoicing.domain.model;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * El comprador cuando pide la factura a su nombre (si no, la factura va a "consumidor final").
 * Valida el formato de cada tipo de documento para que la DIAN no rechace por un dato mal escrito.
 */
public record Adquirente(
    TipoDocumento tipoDocumento, String documento, String nombre, String correo) {

  /** Códigos de la DIAN entre paréntesis (tabla de tipos de documento de identificación). */
  public enum TipoDocumento {
    /** Cédula de ciudadanía (13). */
    CC("13"),
    /** NIT (31), con o sin dígito de verificación. */
    NIT("31"),
    /** Cédula de extranjería (22). */
    CE("22"),
    /** Pasaporte (41). */
    PP("41");

    private final String codigoDian;

    TipoDocumento(String codigoDian) {
      this.codigoDian = codigoDian;
    }

    public String codigoDian() {
      return codigoDian;
    }
  }

  static final int NOMBRE_MAX = 120;
  private static final Pattern SOLO_DIGITOS = Pattern.compile("\\d{5,12}");
  private static final Pattern NIT = Pattern.compile("\\d{5,15}(-\\d)?");
  private static final Pattern ALFANUMERICO = Pattern.compile("[A-Z0-9]{5,20}");
  private static final Pattern CORREO = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

  public Adquirente {
    Objects.requireNonNull(tipoDocumento, "tipoDocumento");
    documento = documento == null ? "" : documento.strip().toUpperCase().replace(".", "");
    Pattern formato =
        switch (tipoDocumento) {
          case CC -> SOLO_DIGITOS;
          case NIT -> NIT;
          case CE, PP -> ALFANUMERICO;
        };
    if (!formato.matcher(documento).matches()) {
      throw new IllegalArgumentException(
          "El número de documento no es válido para " + tipoDocumento);
    }
    nombre = nombre == null ? "" : nombre.strip();
    if (nombre.isEmpty() || nombre.length() > NOMBRE_MAX) {
      throw new IllegalArgumentException(
          "El nombre del cliente debe tener entre 1 y " + NOMBRE_MAX + " caracteres");
    }
    correo = correo == null || correo.isBlank() ? null : correo.strip();
    if (correo != null && !CORREO.matcher(correo).matches()) {
      throw new IllegalArgumentException("El correo del cliente no es válido");
    }
  }

  public Optional<String> correoOpcional() {
    return Optional.ofNullable(correo);
  }
}
