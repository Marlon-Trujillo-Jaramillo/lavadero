-- Spec 015, fase 2: celular del cliente y consentimiento para avisos por WhatsApp.
--
-- Son columnas nuevas de `usuario`, no una tabla nueva: la política RLS `tenant_isolation`
-- (V2, corregida en V9) y el GRANT de V4 son por fila/tabla, así que ya cubren estas columnas sin
-- tocar nada. Dejarlas en `usuario` evita además un JOIN en cada lectura de agenda.
--
--   telefono            celular normalizado: 10 dígitos que empiezan por 3 (Colombia) o
--                       "+" seguido de 11 a 15 dígitos (internacional). Lo valida el dominio
--                       (TelefonoCelular); aquí solo se acota el largo.
--   acepta_whatsapp     el cliente aceptó recibir avisos de su reserva por WhatsApp.
--   acepta_whatsapp_en  cuándo aceptó (evidencia del consentimiento). Se limpia al retirarlo.
--
-- El CHECK garantiza que nunca haya un consentimiento sin celular ni sin fecha, aunque alguien
-- escriba por SQL directo.
alter table usuario
    add column telefono varchar(20),
    add column acepta_whatsapp boolean not null default false,
    add column acepta_whatsapp_en timestamptz,
    add constraint ck_usuario_consentimiento_whatsapp
        check (not acepta_whatsapp or (telefono is not null and acepta_whatsapp_en is not null));
