package com.lavadero.invoicing.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface DatosFiscalesJpaRepository extends JpaRepository<DatosFiscalesJpaEntity, UUID> {

  /** SELECT ... FOR UPDATE: el consecutivo se toma con la fila bloqueada. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select d from DatosFiscalesJpaEntity d where d.tenantId = :tenantId")
  Optional<DatosFiscalesJpaEntity> bloquear(@Param("tenantId") UUID tenantId);
}
