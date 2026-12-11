package com.lavadero.contracts.invoicing;

import com.lavadero.shared.security.AlcanceSucursal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Consulta que facturación ofrece a otros módulos sin que dependan de él (spec 031): el asistente
 * del negocio la recibe como opcional y, si facturación no está en el build, el área de cobros
 * queda vacía. Sin datos del cliente.
 */
public interface ServiciosPorFacturar {

  /** Servicios completados en los últimos {@code dias} días sin factura, dentro del alcance. */
  List<ServicioPorFacturar> listar(AlcanceSucursal alcance, int dias);

  record ServicioPorFacturar(Instant fecha, String servicio, BigDecimal precio) {}
}
