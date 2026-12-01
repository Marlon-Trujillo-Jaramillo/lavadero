package com.lavadero.invoicing.domain.model;

/**
 * PENDIENTE: número reservado, aún sin respuesta del proveedor. EN_PROCESO: la DIAN no ha terminado
 * o no se sabe si llegó (se consulta antes de reenviar). ERROR_ENVIO: no llegó al proveedor.
 * RECHAZADA: la DIAN la rechazó. ACEPTADA: validada, con CUFE.
 */
public enum EstadoFactura {
  PENDIENTE,
  EN_PROCESO,
  ERROR_ENVIO,
  RECHAZADA,
  ACEPTADA;

  /** Se puede volver a enviar, con el MISMO número (nunca uno nuevo para la misma venta). */
  public boolean reintentable() {
    return this != ACEPTADA;
  }
}
