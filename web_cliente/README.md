# web_cliente

Landing pública por negocio (Next.js, export estático). Spec 020, fase 1.

## Correr local
Contra el backend (`GET /api/v1/publico/negocios/{slug}`):

    npm install
    API_BASE_URL=http://localhost:8080 NEGOCIOS=demo-barberia,demo npm run dev

Sin backend (datos de `fixtures/<slug>.json`):

    NEGOCIO_FIXTURES=1 npm run dev

Build estático en `out/`: `npm run build` (falla si el backend no responde; nunca publica una página vacía).

## Variables
- `API_BASE_URL`: backend (default `http://localhost:8080`).
- `NEGOCIOS`: slugs a generar, separados por coma (default `demo-barberia,demo`).
- `NEGOCIO_FIXTURES=1`: lee `fixtures/` en vez de la red (pruebas y CI).
- `NEXT_PUBLIC_BASE_PATH`: subpath de despliegue, p. ej. `/lavadero` en GitHub Pages (default vacío).

## Verificación
`npm run lint && npm run typecheck && npm test && NEGOCIO_FIXTURES=1 npm run build && npm run e2e`
