package com.lavadero.invoicing.domain.repository;

import com.lavadero.invoicing.domain.model.DatosFiscales;
import java.util.Optional;

/** Los del tenant actual (RLS): hay como mucho uno por lavadero. */
public interface DatosFiscalesRepository {

  Optional<DatosFiscales> delTenantActual();

  /** Igual, con la fila bloqueada hasta el fin de la transacción (para tomar un número). */
  Optional<DatosFiscales> delTenantActualParaActualizar();

  DatosFiscales save(DatosFiscales datos);
}
