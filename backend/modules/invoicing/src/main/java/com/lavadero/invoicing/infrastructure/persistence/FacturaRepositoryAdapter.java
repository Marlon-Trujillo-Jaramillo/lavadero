package com.lavadero.invoicing.infrastructure.persistence;

import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.invoicing.domain.model.EstadoFactura;
import com.lavadero.invoicing.domain.model.Factura;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.shared.domain.Money;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class FacturaRepositoryAdapter implements FacturaRepository {

  private final FacturaJpaRepository jpaRepository;

  FacturaRepositoryAdapter(FacturaJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  @Transactional
  public Factura save(Factura f) {
    TotalesFactura t = f.getTotales();
    jpaRepository.save(
        new FacturaJpaEntity(
            f.getId(),
            f.getTenantId(),
            f.getSucursalId(),
            f.getReservaId(),
            f.getPrefijo(),
            f.getNumero(),
            f.getEstado().name(),
            f.getCufe().orElse(null),
            f.getPdfUrl().orElse(null),
            f.getMotivo().orElse(null),
            t.subtotal().monto(),
            t.iva().monto(),
            t.porcentajeIva(),
            t.total().monto(),
            t.total().moneda().getCurrencyCode(),
            f.getAdquirente().map(a -> a.tipoDocumento().name()).orElse(null),
            f.getAdquirente().map(Adquirente::documento).orElse(null),
            f.getAdquirente().map(Adquirente::nombre).orElse(null),
            f.getAdquirente().map(Adquirente::correo).orElse(null),
            f.getCreadaEn(),
            f.getActualizadaEn()));
    return f;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Factura> findById(UUID id) {
    return jpaRepository.findById(id).map(FacturaRepositoryAdapter::toDomain);
  }

  @Override
  @Transactional
  public Optional<Factura> findByIdParaActualizar(UUID id) {
    return jpaRepository.bloquear(id).map(FacturaRepositoryAdapter::toDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Factura> findByReservaId(UUID reservaId) {
    return jpaRepository.findByReservaId(reservaId).map(FacturaRepositoryAdapter::toDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public List<Factura> recientes(UUID sucursalId, int limite) {
    return jpaRepository.recientes(sucursalId, limite).stream()
        .map(FacturaRepositoryAdapter::toDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public long ultimoNumero(String prefijo) {
    return jpaRepository.ultimoNumero(prefijo);
  }

  @Override
  @Transactional(readOnly = true)
  public Set<UUID> reservasFacturadas(Collection<UUID> reservaIds) {
    return reservaIds.isEmpty()
        ? Set.of()
        : new HashSet<>(jpaRepository.reservasFacturadas(reservaIds));
  }

  private static Factura toDomain(FacturaJpaEntity e) {
    TotalesFactura totales =
        new TotalesFactura(
            Money.de(e.getSubtotal(), e.getMoneda()),
            Money.de(e.getIva(), e.getMoneda()),
            Money.de(e.getTotal(), e.getMoneda()),
            e.getPorcentajeIva());
    return new Factura(
        e.getId(),
        e.getTenantId(),
        e.getSucursalId(),
        e.getReservaId(),
        e.getPrefijo(),
        e.getNumero(),
        totales,
        e.getAdquirenteTipoDocumento() == null
            ? null
            : new Adquirente(
                Adquirente.TipoDocumento.valueOf(e.getAdquirenteTipoDocumento()),
                e.getAdquirenteDocumento(),
                e.getAdquirenteNombre(),
                e.getAdquirenteCorreo()),
        EstadoFactura.valueOf(e.getEstado()),
        e.getCufe(),
        e.getPdfUrl(),
        e.getMotivo(),
        e.getCreadaEn(),
        e.getActualizadaEn());
  }
}
