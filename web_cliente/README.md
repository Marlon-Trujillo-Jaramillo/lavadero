# web_cliente

Web pública por negocio de barbería (Next.js, export estático): video de entrada, secuencia del fade ligada al scroll, servicios, "Arma tu corte" con horarios libres y reserva por WhatsApp. Spec 026 (reemplaza la fase 1 de la 020). Solo se generan negocios con vertical BARBERIA, en `/<slugify(nombre)>/`.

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
- `NEXT_PUBLIC_BASE_PATH`: subpath de despliegue; para GitHub Pages `/navaja-site` (default vacío).
- `NEXT_PUBLIC_API_BASE_URL`: API que consulta el navegador para los horarios libres (default: `API_BASE_URL`).
- `NEXT_PUBLIC_NEGOCIO_WHATSAPP`: número para el CTA (demo: `573233075596`). Sin número, el CTA dice "Reserva en la app".
- `NEXT_PUBLIC_HORARIOS_FIXTURE=1`: horarios desde `fixtures/horarios.json` en vez de la red (e2e).

## Verificación
`npm run lint && npm run typecheck && npm test && NEGOCIO_FIXTURES=1 NEXT_PUBLIC_HORARIOS_FIXTURE=1 npm run build && npm run e2e`
