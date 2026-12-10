package com.lavadero.assistant.application.port;

/**
 * El SQL que escribió el modelo no se ejecuta: no pasó el validador o la base lo rechazó. El motivo
 * es interno (se registra y, si fue la base, se le devuelve al modelo para un reintento); al dueño
 * nunca se le muestra.
 */
public class ConsultaDatosRechazada extends RuntimeException {

  private final boolean errorDeLaBase;

  private ConsultaDatosRechazada(String motivo, boolean errorDeLaBase) {
    super(motivo);
    this.errorDeLaBase = errorDeLaBase;
  }

  public static ConsultaDatosRechazada porValidador(String motivo) {
    return new ConsultaDatosRechazada(motivo, false);
  }

  public static ConsultaDatosRechazada porLaBase(String motivo) {
    return new ConsultaDatosRechazada(motivo, true);
  }

  public boolean errorDeLaBase() {
    return errorDeLaBase;
  }
}
