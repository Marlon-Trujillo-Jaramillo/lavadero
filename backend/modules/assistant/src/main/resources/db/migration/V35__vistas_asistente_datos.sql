-- Vistas que el dueño consulta con preguntas en español (spec 030, Text-to-SQL). El modelo solo
-- conoce estas tres vistas; el SQL que escribe pasa por un validador y corre con el rol
-- `lavadero_ia_lector`, en una transacción de solo lectura.
--
-- Dos roles sin login:
--   * `lavadero_ia_vistas` es DUEÑO de las vistas y el único que puede leer (por columna) las
--     tablas base. No es superusuario ni dueño de las tablas, así que la RLS de cada tabla le
--     aplica: las vistas solo ven el negocio de `app.current_tenant_id`.
--   * `lavadero_ia_lector` solo puede leer las tres vistas. Ninguna tabla: así no puede saltarse
--     el filtro de sucursal que vive en las vistas (revisión rls-guardian, 7 dic 2026).
-- Las vistas NO usan security_invoker: corren con los permisos de su dueño (`lavadero_ia_vistas`),
-- nunca con los del superusuario que corre la migración en local.
--
-- Alcance de sucursal, cerrado por defecto: `app.ia_alcance` vale 'TODAS' (ADMIN_TENANT) o el
-- id de la sucursal (ADMIN_SUCURSAL). Sin ese ajuste, las vistas no devuelven filas.
--
-- Nunca en estas vistas: datos del cliente (nombre, teléfono, correo, placa), ids, tenant_id.

do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'lavadero_ia_vistas') then
        create role lavadero_ia_vistas nologin noinherit nosuperuser;
    end if;
    if not exists (select 1 from pg_roles where rolname = 'lavadero_ia_lector') then
        create role lavadero_ia_lector nologin noinherit nosuperuser;
    end if;
end
$$;

-- Para poder entregarle las vistas (alter view ... owner to): en Neon quien migra no es
-- superusuario y PostgreSQL 16 exige poder hacer SET ROLE al nuevo dueño.
grant lavadero_ia_vistas to current_user with set true;

grant usage on schema public to lavadero_ia_vistas, lavadero_ia_lector;
grant select (id, tenant_id, sucursal_id, servicio_id, empleado_id, fecha_hora_inicio, estado,
              precio, precio_lista, promocion_id, comision_porcentaje)
    on reserva to lavadero_ia_vistas;
grant select (id, tenant_id, nombre) on servicio to lavadero_ia_vistas;
grant select (id, tenant_id, nombre) on sucursal to lavadero_ia_vistas;
grant select (id, tenant_id, nombre) on usuario to lavadero_ia_vistas;
grant select (tenant_id, sucursal_id, fecha, categoria, descripcion, monto)
    on gasto to lavadero_ia_vistas;

create view ia_ventas as
select (r.fecha_hora_inicio at time zone 'America/Bogota')::date                     as fecha,
       extract(hour from r.fecha_hora_inicio at time zone 'America/Bogota')::int       as hora,
       (array['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'])
           [extract(dow from r.fecha_hora_inicio at time zone 'America/Bogota')::int + 1] as dia_semana,
       s.nombre                                                                         as servicio,
       su.nombre                                                                        as sucursal,
       u.nombre                                                                         as empleado,
       r.precio                                                                         as precio,
       coalesce(r.precio_lista, r.precio)                                               as precio_lista,
       r.promocion_id is not null                                                       as con_promocion,
       round(r.precio * coalesce(r.comision_porcentaje, 0) / 100, 2)                    as comision
from reserva r
join servicio s on s.id = r.servicio_id
join sucursal su on su.id = r.sucursal_id
left join usuario u on u.id = r.empleado_id
where r.estado = 'COMPLETADA'
  and (current_setting('app.ia_alcance', true) = 'TODAS'
       or r.sucursal_id::text = current_setting('app.ia_alcance', true));

create view ia_reservas as
select (r.fecha_hora_inicio at time zone 'America/Bogota')::date                     as fecha,
       extract(hour from r.fecha_hora_inicio at time zone 'America/Bogota')::int       as hora,
       (array['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'])
           [extract(dow from r.fecha_hora_inicio at time zone 'America/Bogota')::int + 1] as dia_semana,
       s.nombre                                                                         as servicio,
       su.nombre                                                                        as sucursal,
       u.nombre                                                                         as empleado,
       r.estado                                                                         as estado,
       r.precio                                                                         as precio
from reserva r
join servicio s on s.id = r.servicio_id
join sucursal su on su.id = r.sucursal_id
left join usuario u on u.id = r.empleado_id
where current_setting('app.ia_alcance', true) = 'TODAS'
   or r.sucursal_id::text = current_setting('app.ia_alcance', true);

-- Un gasto general (sin sucursal) es del negocio entero: solo lo ve quien ve 'TODAS'.
create view ia_gastos as
select g.fecha       as fecha,
       g.categoria   as categoria,
       g.descripcion as descripcion,
       g.monto       as monto,
       su.nombre     as sucursal
from gasto g
left join sucursal su on su.id = g.sucursal_id
where current_setting('app.ia_alcance', true) = 'TODAS'
   or g.sucursal_id::text = current_setting('app.ia_alcance', true);

-- Cambiar el dueño exige que el nuevo dueño tenga CREATE en el esquema. Un superusuario se salta
-- esa regla (por eso en local pasaba); en Neon, no. Se da solo para la entrega y se quita.
grant create on schema public to lavadero_ia_vistas;
alter view ia_ventas owner to lavadero_ia_vistas;
alter view ia_reservas owner to lavadero_ia_vistas;
alter view ia_gastos owner to lavadero_ia_vistas;
revoke create on schema public from lavadero_ia_vistas;

-- `lavadero_app` cambia al lector con `set local role` solo para ejecutar el SQL del modelo.
-- Sin herencia: lavadero_app no recibe los permisos del lector, solo puede volverse él.
grant lavadero_ia_lector to lavadero_app with inherit false, set true;
grant select on ia_ventas, ia_reservas, ia_gastos to lavadero_ia_lector;
