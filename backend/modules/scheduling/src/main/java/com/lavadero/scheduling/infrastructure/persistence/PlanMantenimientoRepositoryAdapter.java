package com.lavadero.scheduling.infrastructure.persistence;

import com.lavadero.scheduling.domain.model.mantenimiento.PlanMantenimiento;
import com.lavadero.scheduling.domain.repository.PlanMantenimientoRepository;
import com.lavadero.shared.security.TenantContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * SQL directo (como el CRM): la tabla es pequeña y el "crear o reemplazar" es un {@code upsert}.
 * Corre dentro de la transacción del caso de uso, así que RLS aplica; además cada consulta filtra
 * por el tenant actual de forma explícita (defensa en profundidad, en lugar del filtro de Hibernate
 * que solo existe para entidades JPA).
 */
@Repository
class PlanMantenimientoRepositoryAdapter implements PlanMantenimientoRepository {

  private final NamedParameterJdbcTemplate jdbc;

  PlanMantenimientoRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public PlanMantenimiento guardar(PlanMantenimiento plan, Instant actualizadoEn) {
    jdbc.update(
        """
        insert into plan_mantenimiento
          (tenant_id, servicio_id, intervalo_km, intervalo_dias, actualizado_en)
        values (:tenant, :servicio, :km, :dias, :ahora)
        on conflict (tenant_id, servicio_id) do update
          set intervalo_km = excluded.intervalo_km,
              intervalo_dias = excluded.intervalo_dias,
              actualizado_en = excluded.actualizado_en
        """,
        new MapSqlParameterSource()
            .addValue("tenant", plan.tenantId())
            .addValue("servicio", plan.servicioId())
            .addValue("km", plan.intervaloKm())
            .addValue("dias", plan.intervaloDias())
            .addValue("ahora", Timestamp.from(actualizadoEn)));
    return plan;
  }

  @Override
  @Transactional(readOnly = true)
  public List<PlanMantenimiento> listar() {
    return jdbc.query(
        """
        select tenant_id, servicio_id, intervalo_km, intervalo_dias
        from plan_mantenimiento
        where tenant_id = :tenant
        """,
        Map.of("tenant", TenantContext.requerido()),
        (rs, i) ->
            new PlanMantenimiento(
                rs.getObject("tenant_id", UUID.class),
                rs.getObject("servicio_id", UUID.class),
                (Integer) rs.getObject("intervalo_km"),
                (Integer) rs.getObject("intervalo_dias")));
  }
}
