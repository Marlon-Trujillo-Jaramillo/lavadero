package com.lavadero.identity.infrastructure.persistence;

import com.lavadero.identity.domain.repository.ComisionEmpleadoRepository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** SQL directo sobre {@code usuario}; corre en la transacción del caso de uso (RLS aplica). */
@Repository
class ComisionEmpleadoRepositoryAdapter implements ComisionEmpleadoRepository {

  private final NamedParameterJdbcTemplate jdbc;

  ComisionEmpleadoRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
  public Map<UUID, BigDecimal> porcentajes(Collection<UUID> empleadoIds) {
    Map<UUID, BigDecimal> porcentajes = new HashMap<>();
    if (empleadoIds.isEmpty()) {
      return porcentajes;
    }
    jdbc.query(
        "select id, comision_porcentaje from usuario where id in (:ids)",
        new MapSqlParameterSource("ids", empleadoIds),
        rs -> {
          porcentajes.put(rs.getObject("id", UUID.class), rs.getBigDecimal("comision_porcentaje"));
        });
    return porcentajes;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void guardar(UUID empleadoId, BigDecimal porcentaje) {
    jdbc.update(
        "update usuario set comision_porcentaje = :porcentaje where id = :id",
        new MapSqlParameterSource("id", empleadoId).addValue("porcentaje", porcentaje));
  }
}
