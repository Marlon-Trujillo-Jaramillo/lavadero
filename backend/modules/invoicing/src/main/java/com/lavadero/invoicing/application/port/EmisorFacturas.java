package com.lavadero.invoicing.application.port;

/**
 * Quien firma y transmite la factura a la DIAN: un proveedor autorizado (MATIAS API en sandbox) o
 * el emisor simulado de la demo. Nunca lanza por fallos del proveedor: los devuelve como resultado
 * para que la factura quede con su estado y su motivo.
 */
public interface EmisorFacturas {

  ResultadoEmision emitir(SolicitudEmision solicitud);

  /** "simulado" o el nombre del proveedor; el panel lo muestra para no confundir pruebas. */
  String nombre();
}
