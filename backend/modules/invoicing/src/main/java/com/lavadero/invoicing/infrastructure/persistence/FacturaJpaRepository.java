package com.lavadero.invoicing.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface FacturaJpaRepository extends JpaRepository<FacturaJpaEntity, UUID> {

  Optional<FacturaJpaEntity> findByReservaId(UUID reservaId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select f from FacturaJpaEntity f where f.id = :id")
  Optional<FacturaJpaEntity> bloquear(@Param("id") UUID id);

  @Query(
      nativeQuery = true,
      value =
          "select * from factura "
              + "where (cast(:sucursalId as uuid) is null or sucursal_id = :sucursalId) "
              + "order by creada_en desc limit :limite")
  List<FacturaJpaEntity> recientes(
      @Param("sucursalId") UUID sucursalId, @Param("limite") int limite);

  @Query("select coalesce(max(f.numero), 0) from FacturaJpaEntity f where f.prefijo = :prefijo")
  long ultimoNumero(@Param("prefijo") String prefijo);

  @Query("select f.reservaId from FacturaJpaEntity f where f.reservaId in :reservaIds")
  List<UUID> reservasFacturadas(@Param("reservaIds") Collection<UUID> reservaIds);
}
