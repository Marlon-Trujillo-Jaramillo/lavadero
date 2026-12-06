-- Comisión por empleado (spec 022): porcentaje que cobra cada empleado sobre el precio de los
-- servicios que completa. Se congela en la reserva al completarla (V33), así que cambiarlo aquí no
-- altera comisiones pasadas. Clientes y admins lo tienen en 0 y no se usa.
alter table usuario
    add column comision_porcentaje numeric(5, 2) not null default 0,
    add constraint ck_usuario_comision_porcentaje
        check (comision_porcentaje >= 0 and comision_porcentaje <= 100);

-- Para la FK compuesta reserva.(empleado_id, tenant_id) de V33 (misma defensa que V31): la base
-- impide asignar a una reserva del lavadero A un empleado del lavadero B.
alter table usuario add constraint uq_usuario_id_tenant unique (id, tenant_id);
