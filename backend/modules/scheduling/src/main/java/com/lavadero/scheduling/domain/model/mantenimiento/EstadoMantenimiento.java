package com.lavadero.scheduling.domain.model.mantenimiento;

/** Semáforo del mantenimiento de un vehículo para un servicio. */
public enum EstadoMantenimiento {
  /** Ya pasó el kilometraje o la fecha del siguiente servicio. */
  VENCIDO,
  /** Faltan 15 días o menos, o el 10 % del intervalo en km o menos. */
  PROXIMO,
  /** El plan es solo por km y no hay lectura del último servicio: no se puede saber. */
  SIN_DATOS,
  AL_DIA
}
