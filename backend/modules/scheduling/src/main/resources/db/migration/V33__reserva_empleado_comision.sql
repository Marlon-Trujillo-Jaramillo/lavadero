-- Empleado que atiende la reserva y porcentaje de comisión congelado al completarla (spec 022).
-- Sin tablas nuevas: RLS, grants e índice de tenant de `reserva` no cambian.
alter table reserva
    add column empleado_id uuid,
    -- Solo en reservas COMPLETADA con empleado: el porcentaje vigente del empleado en ese momento.
    add column comision_porcentaje numeric(5, 2),
    add constraint fk_reserva_empleado_mismo_tenant
        foreign key (empleado_id, tenant_id) references usuario (id, tenant_id),
    add constraint ck_reserva_comision_porcentaje
        check (comision_porcentaje is null or (comision_porcentaje >= 0 and comision_porcentaje <= 100));

-- Dos consultas reales: "¿este empleado está libre en este horario?" (al reservar o reasignar) y
-- el reporte de comisiones por rango. También cubre la FK.
create index idx_reserva_empleado_horario on reserva (empleado_id, fecha_hora_inicio)
    where empleado_id is not null;
