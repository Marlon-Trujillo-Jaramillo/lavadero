-- Defensa en profundidad (revisión de seguridad del 2026-12-02): la factura apuntaba a su sucursal
-- y a su reserva solo por id, así que la base no impedía una factura del lavadero A con una
-- sucursal o reserva del lavadero B. Hoy ningún código recibe esos ids del cliente (salen de la
-- reserva ya filtrada por RLS), pero si alguno lo hiciera, estas FK compuestas lo frenan en la base.
--
-- Sin tablas nuevas: RLS, grants e índices de tenant no cambian.

-- Una FK compuesta necesita una restricción única con esas columnas en la tabla referida.
alter table sucursal add constraint uq_sucursal_id_tenant unique (id, tenant_id);
alter table reserva add constraint uq_reserva_id_tenant unique (id, tenant_id);

alter table factura
    drop constraint factura_sucursal_id_fkey,
    drop constraint factura_reserva_id_fkey,
    add constraint fk_factura_sucursal_mismo_tenant
        foreign key (sucursal_id, tenant_id) references sucursal (id, tenant_id),
    add constraint fk_factura_reserva_mismo_tenant
        foreign key (reserva_id, tenant_id) references reserva (id, tenant_id);
