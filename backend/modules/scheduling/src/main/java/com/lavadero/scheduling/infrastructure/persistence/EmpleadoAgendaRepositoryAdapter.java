package com.lavadero.scheduling.infrastructure.persistence;

import com.lavadero.scheduling.domain.model.EmpleadoDeAgenda;
import com.lavadero.scheduling.domain.model.PorcentajeComision;
import com.lavadero.scheduling.domain.repository.EmpleadoAgendaRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lee empleados de {@code usuario} + {@code usuario_rol}. Corre en la transacción del caso de uso:
 * RLS sobre {@code usuario} deja fuera a otros tenants aunque se pida su id.
 */
@Repository
class EmpleadoAgendaRepositoryAdapter implements EmpleadoAgendaRepository {

  private static final String SELECT_EMPLEADOS =
      """
      select u.id, u.nombre, u.sucursal_id, u.comision_porcentaje
      from usuario u
      where exists (select 1 from usuario_rol r where r.usuario_id = u.id and r.rol = 'EMPLEADO')
      """;

  private final NamedParameterJdbcTemplate jdbc;

  EmpleadoAgendaRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
  public Optional<EmpleadoDeAgenda> buscarActivo(UUID empleadoId) {
    return jdbc
        .query(
            SELECT_EMPLEADOS + " and u.estado = 'ACTIVO' and u.id = :id",
            new MapSqlParameterSource("id", empleadoId),
            EmpleadoAgendaRepositoryAdapter::mapear)
        .stream()
        .findFirst();
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
  public List<EmpleadoDeAgenda> listarActivosDeSucursal(UUID sucursalId) {
    return jdbc.query(
        SELECT_EMPLEADOS
            + " and u.estado = 'ACTIVO' and u.sucursal_id = :sucursal order by u.nombre",
        new MapSqlParameterSource("sucursal", sucursalId),
        EmpleadoAgendaRepositoryAdapter::mapear);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
  public Map<UUID, String> nombres(Collection<UUID> empleadoIds) {
    Map<UUID, String> nombres = new HashMap<>();
    if (empleadoIds.isEmpty()) {
      return nombres;
    }
    jdbc.query(
        "select id, nombre from usuario where id in (:ids)",
        new MapSqlParameterSource("ids", empleadoIds),
        rs -> {
          nombres.put(rs.getObject("id", UUID.class), rs.getString("nombre"));
        });
    return nombres;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
  public Optional<PorcentajeComision> porcentajeDe(UUID empleadoId) {
    return jdbc
        .query(
            SELECT_EMPLEADOS + " and u.id = :id",
            new MapSqlParameterSource("id", empleadoId),
            EmpleadoAgendaRepositoryAdapter::mapear)
        .stream()
        .findFirst()
        .map(EmpleadoDeAgenda::comision);
  }

  private static EmpleadoDeAgenda mapear(ResultSet rs, int fila) throws SQLException {
    return new EmpleadoDeAgenda(
        rs.getObject("id", UUID.class),
        rs.getString("nombre"),
        rs.getObject("sucursal_id", UUID.class),
        PorcentajeComision.de(rs.getBigDecimal("comision_porcentaje")));
  }
}
