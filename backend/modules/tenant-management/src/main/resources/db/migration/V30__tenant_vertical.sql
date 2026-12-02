-- Spec 017: tipo de negocio (la "cara" del motor de citas). Todo negocio existente es lavadero.
-- `tenant` es raíz de plataforma sin RLS (V1): no cambia ninguna política. Sin índice: no se
-- filtra por vertical.
ALTER TABLE tenant
    ADD COLUMN vertical VARCHAR(20) NOT NULL DEFAULT 'LAVADERO'
        CONSTRAINT tenant_vertical_valida CHECK (vertical IN ('LAVADERO', 'BARBERIA'));
