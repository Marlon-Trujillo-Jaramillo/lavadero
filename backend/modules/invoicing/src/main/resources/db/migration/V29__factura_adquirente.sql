-- Factura a nombre del cliente (docs/specs/018): si el comprador la pide con su NIT o cédula
-- (p. ej. para deducir costos) es obligatorio expedirla así. Todas null = consumidor final.
-- Se guardan en la factura para que un reintento salga con los mismos datos.
-- La tabla ya tiene RLS forzada (V28); agregar columnas no la cambia.

alter table factura
    add column adquirente_tipo_documento varchar(4),
    add column adquirente_documento      varchar(20),
    add column adquirente_nombre         varchar(120),
    add column adquirente_correo         varchar(254),
    add constraint ck_factura_adquirente check (
        (adquirente_tipo_documento is null and adquirente_documento is null
            and adquirente_nombre is null and adquirente_correo is null)
        or (adquirente_tipo_documento in ('CC', 'NIT', 'CE', 'PP')
            and adquirente_documento is not null and adquirente_nombre is not null));
