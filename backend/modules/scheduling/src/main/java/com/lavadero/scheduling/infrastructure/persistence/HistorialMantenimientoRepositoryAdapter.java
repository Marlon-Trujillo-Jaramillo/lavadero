package com.lavadero.scheduling.infrastructure.persistence;

import com.lavadero.scheduling.domain.model.mantenimiento.ServicioRealizado;
import com.lavadero.scheduling.domain.model.mantenimiento.UltimoServicioVehiculo;
import com.lavadero.scheduling.domain.repository.HistorialMantenimientoRepository;
import com.lavadero.shared.security.TenantContext;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modelo de lectura del semáforo de mantenimiento: una sola consulta sobre reserva, vehículo, plan
 * y lecturas. Como el CRM ({@link ClienteCrmRepositoryAdapter}), lee además el nombre del servicio
 * directo de la tabla `servicio` de catalog: es un acoplamiento aceptado y acotado a este modelo de
 * lectura (resolverlo por el caso de uso de catalog serían N llamadas más). Todo el SQL es
 * constante; RLS aplica por la transacción del caso de uso y la consulta filtra además por tenant.
 * El índice parcial {@code idx_reserva_vehiculo_servicio_completada} (V36) sirve al {@code distinct
 * on}.
 */
@Repository
class HistorialMantenimientoRepositoryAdapter implements HistorialMantenimientoRepository {

  private static final ZoneId ZONA = ZoneId.of("America/Bogota");

  private final NamedParameterJdbcTemplate jdbc;

  HistorialMantenimientoRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public List<UltimoServicioVehiculo> ultimosServiciosConPlan(UUID sucursalId) {
    return jdbc.query(
        """
        select * from (
          select distinct on (r.vehiculo_id, r.servicio_id)
                 r.vehiculo_id, v.placa, v.marca, r.servicio_id, s.nombre as servicio_nombre,
                 r.fecha_hora_inicio, r.sucursal_id, l.kilometraje
          from reserva r
          join vehiculo v on v.id = r.vehiculo_id and v.activo
          join servicio s on s.id = r.servicio_id
          join plan_mantenimiento p on p.servicio_id = r.servicio_id and p.tenant_id = r.tenant_id
          left join lectura_kilometraje l on l.reserva_id = r.id
          where r.tenant_id = :tenant
            and r.estado = 'COMPLETADA'
          order by r.vehiculo_id, r.servicio_id, r.fecha_hora_inicio desc
        ) ultimos
        where cast(:sucursal as uuid) is null or sucursal_id = cast(:sucursal as uuid)
        """,
        new MapSqlParameterSource()
            .addValue("tenant", TenantContext.requerido())
            .addValue("sucursal", sucursalId),
        (rs, i) ->
            new UltimoServicioVehiculo(
                rs.getObject("vehiculo_id", UUID.class),
                rs.getString("placa"),
                rs.getString("marca"),
                rs.getObject("servicio_id", UUID.class),
                rs.getString("servicio_nombre"),
                new ServicioRealizado(
                    rs.getTimestamp("fecha_hora_inicio").toInstant().atZone(ZONA).toLocalDate(),
                    (Integer) rs.getObject("kilometraje"))));
  }
}
