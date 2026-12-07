-- Base de conocimiento por negocio para el asistente (spec 029): documentos que escribe el dueño
-- (políticas, preguntas frecuentes, cuidados) y sus fragmentos, con un vector (pgvector) para buscar
-- por significado y un tsvector para buscar por palabras.

create extension if not exists vector;
create extension if not exists unaccent;

-- `unaccent` no es inmutable (depende del diccionario configurado) y una columna generada exige
-- funciones inmutables. Esta envoltura fija el diccionario, así que sí lo es. Así "politica"
-- encuentra "política".
create or replace function f_unaccent(texto text) returns text
    language sql immutable parallel safe strict
as $$ select public.unaccent('public.unaccent'::regdictionary, texto) $$;

create table documento_conocimiento (
    id                  uuid primary key,
    tenant_id           uuid not null references tenant (id),
    titulo              varchar(120) not null,
    categoria           varchar(20) not null,
    contenido           varchar(8000) not null,
    activo              boolean not null default true,
    creado_en           timestamptz not null,
    actualizado_en      timestamptz not null,
    -- Destino de la FK compuesta de los fragmentos: un fragmento no puede colgar de un documento
    -- de otro negocio.
    constraint uq_documento_conocimiento_id_tenant unique (id, tenant_id),
    constraint ck_documento_conocimiento_categoria
        check (categoria in ('POLITICA', 'PREGUNTA_FRECUENTE', 'CUIDADOS', 'OTRO'))
);

create index idx_documento_conocimiento_tenant_id on documento_conocimiento (tenant_id);

create table fragmento_conocimiento (
    id                  uuid primary key,
    tenant_id           uuid not null references tenant (id),
    documento_id        uuid not null,
    orden               integer not null,
    -- Copia del título del documento: la columna generada `tsv` no puede leer otra tabla, y
    -- buscar "cancelación" debe encontrar los párrafos de "Política de cancelación".
    titulo              varchar(120) not null,
    texto               text not null,
    -- 384 = paraphrase-multilingual-MiniLM-L12-v2. Null mientras el servicio de embeddings no
    -- responda: el fragmento se encuentra igual por texto.
    embedding           vector(384),
    tsv                 tsvector generated always as
                            (to_tsvector('spanish', f_unaccent(titulo || ' ' || texto))) stored,
    constraint fk_fragmento_documento_mismo_tenant
        foreign key (documento_id, tenant_id)
        references documento_conocimiento (id, tenant_id) on delete cascade,
    constraint uq_fragmento_documento_orden unique (documento_id, orden)
);

-- Sin índice HNSW a propósito (ver spec 029): con RLS el filtro por tenant se aplica después del
-- índice aproximado y un negocio pequeño recibiría menos resultados. La búsqueda exacta sobre los
-- fragmentos de un negocio (decenas) usa este índice.
create index idx_fragmento_conocimiento_tenant_id on fragmento_conocimiento (tenant_id);
create index idx_fragmento_conocimiento_tsv on fragmento_conocimiento using gin (tsv);
-- La FK compuesta queda cubierta por uq_fragmento_documento_orden (documento_id primero).

alter table documento_conocimiento enable row level security;
alter table documento_conocimiento force row level security;
create policy tenant_isolation on documento_conocimiento
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

alter table fragmento_conocimiento enable row level security;
alter table fragmento_conocimiento force row level security;
create policy tenant_isolation on fragmento_conocimiento
    using (tenant_id = nullif(current_setting('app.current_tenant_id', true), '')::uuid);

grant select, insert, update, delete on documento_conocimiento to lavadero_app;
grant select, insert, update, delete on fragmento_conocimiento to lavadero_app;
