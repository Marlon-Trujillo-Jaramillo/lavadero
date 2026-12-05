package com.lavadero.invoicing.domain.repository;

import com.lavadero.invoicing.domain.model.Factura;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface FacturaRepository {

  Factura save(Factura factura);

  Optional<Factura> findById(UUID id);

  /** Con la fila bloqueada hasta el fin de la transacción ({@code select … for update}). */
  Optional<Factura> findByIdParaActualizar(UUID id);

  Optional<Factura> findByReservaId(UUID reservaId);

  /** Las más recientes primero. {@code sucursalId} null = todo el lavadero. */
  List<Factura> recientes(UUID sucursalId, int limite);

  /** El número más alto ya usado con este prefijo en el lavadero; 0 si no hay facturas. */
  long ultimoNumero(String prefijo);

  /** De estas reservas, cuáles ya tienen factura. */
  Set<UUID> reservasFacturadas(Collection<UUID> reservaIds);
}
