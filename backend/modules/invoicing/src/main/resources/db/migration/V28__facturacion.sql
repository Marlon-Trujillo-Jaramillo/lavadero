-- Facturación electrónica (docs/specs/018-facturacion-electronica.md). Dos tablas, ambas con
-- tenant_id y RLS como el resto: los datos fiscales del lavadero (con el consecutivo de su
-- resolución de numeración) y una factura por reserva completada.

create table datos_fiscales (
    tenant_id         uuid primary key references tenant (id),
    nit               varchar(20) not null,
    razon_social      varchar(120) not null,
    resolucion        varchar(30) not null,
    prefijo           varchar(10) not null,
    rango_desde       bigint not null,
    rango_hasta       bigint not null,
    -- Próximo número a usar. Se toma con SELECT ... FOR UPDATE en la misma transacción que crea
    -- la factura: dos facturas simultáneas nunca reciben el mismo número.
    siguiente_numero  bigint not null,
    porcentaje_iva    numeric(5, 2) not null,
    actualizado_en    timestamptz not null,
    constraint ck_datos_fiscales_rango check (rango_desde > 0 and rango_desde <= rango_hasta),
    constraint ck_datos_fiscales_siguiente check (siguiente_numero >= rango_desde),
    constraint ck_datos_fiscales_iva check (porcentaje_iva >= 0 and porcentaje_iva <= 100)
);

alter table datos_fiscales enable row level security;
alter table datos_fiscales force row level security;

create policy tenant_isolation on datos_fiscales
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

grant select, insert, update, delete on datos_fiscales to lavadero_app;

create table factura (
    id              uuid primary key,
    tenant_id       uuid not null references tenant (id),
    sucursal_id     uuid not null references sucursal (id),
    reserva_id      uuid not null references reserva (id),
    prefijo         varchar(10) not null,
    numero          bigint not null,
    estado          varchar(16) not null,
    -- CUFE: código único que la DIAN asigna a la factura aceptada (SHA-384 en hexadecimal).
    cufe            varchar(128),
    pdf_url         varchar(500),
    motivo          varchar(500),
    subtotal        numeric(12, 2) not null,
    iva             numeric(12, 2) not null,
    -- El IVA con que se emitió: si el lavadero lo cambia después, la factura conserva el suyo.
    porcentaje_iva  numeric(5, 2) not null,
    total           numeric(12, 2) not null,
    moneda          varchar(3) not null,
    creada_en       timestamptz not null,
    actualizada_en  timestamptz not null,
    -- Una factura por reserva: un doble clic o dos pestañas no facturan dos veces el mismo servicio.
    constraint uq_factura_reserva unique (reserva_id),
    constraint uq_factura_numero unique (tenant_id, prefijo, numero),
    constraint ck_factura_estado check (
        estado in ('PENDIENTE', 'ACEPTADA', 'RECHAZADA', 'EN_PROCESO', 'ERROR_ENVIO')),
    constraint ck_factura_total check (total > 0 and subtotal >= 0 and iva >= 0)
);

-- El panel lista las facturas del lavadero (o de una sucursal) de la más reciente a la más antigua.
create index idx_factura_tenant_creada on factura (tenant_id, creada_en desc);
create index idx_factura_sucursal_id on factura (sucursal_id);

alter table factura enable row level security;
alter table factura force row level security;

create policy tenant_isolation on factura
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

grant select, insert, update, delete on factura to lavadero_app;
