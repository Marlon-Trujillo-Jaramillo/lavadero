package com.lavadero.invoicing.application.port;

/** Qué pasó con el envío. {@code cufe} solo en ACEPTADA; {@code motivo} en los demás. */
public record ResultadoEmision(Resultado resultado, String cufe, String pdfUrl, String motivo) {

  public enum Resultado {
    /** La DIAN la validó. */
    ACEPTADA,
    /** La DIAN la rechazó (datos inválidos): se corrige y se reenvía con el mismo número. */
    RECHAZADA,
    /** La DIAN no terminó, o no se sabe si llegó: se consulta antes de reenviar. */
    EN_PROCESO,
    /** No llegó al proveedor (red, credenciales): se puede reintentar. */
    ERROR
  }

  public static ResultadoEmision aceptada(String cufe, String pdfUrl) {
    return new ResultadoEmision(Resultado.ACEPTADA, cufe, pdfUrl, null);
  }

  public static ResultadoEmision con(Resultado resultado, String motivo) {
    return new ResultadoEmision(resultado, null, null, motivo);
  }
}
