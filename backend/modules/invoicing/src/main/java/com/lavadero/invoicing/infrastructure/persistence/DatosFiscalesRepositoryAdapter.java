package com.lavadero.invoicing.infrastructure.persistence;

import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.repository.DatosFiscalesRepository;
import com.lavadero.shared.security.TenantContext;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class DatosFiscalesRepositoryAdapter implements DatosFiscalesRepository {

  private final DatosFiscalesJpaRepository jpaRepository;

  DatosFiscalesRepositoryAdapter(DatosFiscalesJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<DatosFiscales> delTenantActual() {
    return jpaRepository
        .findById(TenantContext.requerido())
        .map(DatosFiscalesRepositoryAdapter::toDomain);
  }

  /** Sin readOnly: el bloqueo de fila exige una transacción de escritura (la del llamador). */
  @Override
  @Transactional
  public Optional<DatosFiscales> delTenantActualParaActualizar() {
    return jpaRepository
        .bloquear(TenantContext.requerido())
        .map(DatosFiscalesRepositoryAdapter::toDomain);
  }

  @Override
  @Transactional
  public DatosFiscales save(DatosFiscales d) {
    jpaRepository.save(
        new DatosFiscalesJpaEntity(
            d.getTenantId(),
            d.getNit(),
            d.getRazonSocial(),
            d.getResolucion(),
            d.getPrefijo(),
            d.getRangoDesde(),
            d.getRangoHasta(),
            d.getSiguienteNumero(),
            d.getPorcentajeIva(),
            d.getActualizadoEn()));
    return d;
  }

  private static DatosFiscales toDomain(DatosFiscalesJpaEntity e) {
    return new DatosFiscales(
        e.getTenantId(),
        e.getNit(),
        e.getRazonSocial(),
        e.getResolucion(),
        e.getPrefijo(),
        e.getRangoDesde(),
        e.getRangoHasta(),
        e.getSiguienteNumero(),
        e.getPorcentajeIva(),
        e.getActualizadoEn());
  }
}
