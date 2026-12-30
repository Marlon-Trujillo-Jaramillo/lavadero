-- Mantenimiento preventivo por vehículo (spec 035).
--
-- plan_mantenimiento: cada cuánto se repite un servicio del catálogo (km, días o ambos; lo que
-- llegue primero). Un plan por servicio y tenant.
-- lectura_kilometraje: el odómetro del vehículo, anotado por el empleado al completar una
-- reserva. Con dos lecturas o más se calcula cuántos km recorre al día.

-- Las FK llevan (id, tenant_id): Postgres no aplica RLS al validar una FK, así que una FK simple
-- aceptaría el vehículo o el servicio de otro tenant (mismo patrón que V31 y V33).
alter table servicio add constraint uq_servicio_id_tenant unique (id, tenant_id);
alter table vehiculo add constraint uq_vehiculo_id_tenant unique (id, tenant_id);
-- En reserva ya la crea V31 (invoicing); este módulo solo, en sus pruebas, corre sin esa migración.
do $$
begin
    if not exists (select 1 from pg_constraint
                   where conname = 'uq_reserva_id_tenant' and conrelid = 'reserva'::regclass) then
        alter table reserva add constraint uq_reserva_id_tenant unique (id, tenant_id);
    end if;
end $$;

create table plan_mantenimiento (
    tenant_id       uuid not null references tenant (id),
    servicio_id     uuid not null,
    intervalo_km    integer,
    intervalo_dias  integer,
    actualizado_en  timestamptz not null,
    primary key (tenant_id, servicio_id),
    constraint fk_plan_mantenimiento_servicio
        foreign key (servicio_id, tenant_id) references servicio (id, tenant_id),
    constraint ck_plan_mantenimiento_algun_intervalo
        check (intervalo_km is not null or intervalo_dias is not null),
    constraint ck_plan_mantenimiento_km check (intervalo_km is null or intervalo_km between 100 and 200000),
    constraint ck_plan_mantenimiento_dias check (intervalo_dias is null or intervalo_dias between 1 and 3650)
);

-- La PK empieza por tenant_id (cubre la FK a tenant y el listado). La FK a servicio lleva su índice.
create index idx_plan_mantenimiento_servicio_id on plan_mantenimiento (servicio_id);

alter table plan_mantenimiento enable row level security;
alter table plan_mantenimiento force row level security;

create policy tenant_isolation on plan_mantenimiento
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

grant select, insert, update, delete on plan_mantenimiento to lavadero_app;

create table lectura_kilometraje (
    id              uuid primary key,
    tenant_id       uuid not null references tenant (id),
    vehiculo_id     uuid not null,
    -- La reserva en la que se anotó; una lectura por reserva.
    reserva_id      uuid,
    kilometraje     integer not null check (kilometraje between 0 and 3000000),
    registrada_en   timestamptz not null,
    constraint fk_lectura_kilometraje_vehiculo
        foreign key (vehiculo_id, tenant_id) references vehiculo (id, tenant_id),
    constraint fk_lectura_kilometraje_reserva
        foreign key (reserva_id, tenant_id) references reserva (id, tenant_id)
);

create index idx_lectura_kilometraje_tenant_id on lectura_kilometraje (tenant_id);
-- Consulta real: lecturas de un vehículo en orden (la última y el ritmo de km por día).
create index idx_lectura_kilometraje_vehiculo on lectura_kilometraje (vehiculo_id, registrada_en);
create unique index uq_lectura_kilometraje_reserva on lectura_kilometraje (reserva_id)
    where reserva_id is not null;

alter table lectura_kilometraje enable row level security;
alter table lectura_kilometraje force row level security;

create policy tenant_isolation on lectura_kilometraje
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

grant select, insert, update, delete on lectura_kilometraje to lavadero_app;

-- Consulta real del semáforo: la última reserva COMPLETADA por vehículo y servicio
-- (`distinct on (vehiculo_id, servicio_id) ... order by fecha_hora_inicio desc`).
create index idx_reserva_vehiculo_servicio_completada
    on reserva (vehiculo_id, servicio_id, fecha_hora_inicio desc)
    where estado = 'COMPLETADA' and vehiculo_id is not null;
