package com.lavadero.scheduling.infrastructure.persistence;

import com.lavadero.scheduling.domain.model.mantenimiento.LecturaKilometraje;
import com.lavadero.scheduling.domain.repository.LecturaKilometrajeRepository;
import com.lavadero.shared.security.TenantContext;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecturas del odómetro, en SQL directo como el CRM. Todo el SQL es constante y los valores van
 * como parámetros. RLS aplica por la transacción del caso de uso; cada consulta filtra además por
 * el tenant actual.
 */
@Repository
class LecturaKilometrajeRepositoryAdapter implements LecturaKilometrajeRepository {

  private final NamedParameterJdbcTemplate jdbc;

  LecturaKilometrajeRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public LecturaKilometraje guardar(LecturaKilometraje lectura) {
    jdbc.update(
        """
        insert into lectura_kilometraje
          (id, tenant_id, vehiculo_id, reserva_id, kilometraje, registrada_en)
        values (:id, :tenant, :vehiculo, :reserva, :km, :en)
        """,
        new MapSqlParameterSource()
            .addValue("id", lectura.id())
            .addValue("tenant", lectura.tenantId())
            .addValue("vehiculo", lectura.vehiculoId())
            .addValue("reserva", lectura.reservaId())
            .addValue("km", lectura.kilometraje())
            .addValue("en", Timestamp.from(lectura.registradaEn())));
    return lectura;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Integer> ultimoKilometraje(UUID vehiculoId) {
    return jdbc
        .queryForList(
            """
            select kilometraje from lectura_kilometraje
            where tenant_id = :tenant and vehiculo_id = :vehiculo
            order by registrada_en desc
            limit 1
            """,
            Map.of("tenant", TenantContext.requerido(), "vehiculo", vehiculoId),
            Integer.class)
        .stream()
        .findFirst();
  }

  @Override
  @Transactional(readOnly = true)
  public List<LecturaKilometraje> deVehiculos(Collection<UUID> vehiculoIds) {
    if (vehiculoIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        """
        select id, tenant_id, vehiculo_id, reserva_id, kilometraje, registrada_en
        from lectura_kilometraje
        where tenant_id = :tenant and vehiculo_id in (:vehiculos)
        """,
        Map.of("tenant", TenantContext.requerido(), "vehiculos", vehiculoIds),
        LecturaKilometrajeRepositoryAdapter::fila);
  }

  @Override
  @Transactional
  public void actualizarKilometraje(LecturaKilometraje lectura) {
    jdbc.update(
        "update lectura_kilometraje set kilometraje = :km where tenant_id = :tenant and id = :id",
        Map.of(
            "km", lectura.kilometraje(),
            "tenant", TenantContext.requerido(),
            "id", lectura.id()));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<LecturaKilometraje> deReserva(UUID reservaId) {
    return jdbc
        .query(
            """
            select id, tenant_id, vehiculo_id, reserva_id, kilometraje, registrada_en
            from lectura_kilometraje
            where tenant_id = :tenant and reserva_id = :reserva
            """,
            Map.of("tenant", TenantContext.requerido(), "reserva", reservaId),
            LecturaKilometrajeRepositoryAdapter::fila)
        .stream()
        .findFirst();
  }

  private static LecturaKilometraje fila(ResultSet rs, int i) throws SQLException {
    return new LecturaKilometraje(
        rs.getObject("id", UUID.class),
        rs.getObject("tenant_id", UUID.class),
        rs.getObject("vehiculo_id", UUID.class),
        rs.getObject("reserva_id", UUID.class),
        rs.getInt("kilometraje"),
        rs.getTimestamp("registrada_en").toInstant());
  }
}
