# Spec 020 · Web del cliente en React (Next.js): landing, reserva y tarjeta de sellos

5 de diciembre de 2026 · **Fase 1 hecha el 6 dic 2026** (falta publicarla); Fases 2 y 3 sin empezar. Va después de la 019 y antes o junto al paso 6 del plan de barberías (`Desktop/Proyectos/Nuevas aplicaciones - análisis de nichos.md`).

## Por qué (dos razones a la vez)
1. **Producto:** el cliente de una barbería no quiere bajar una app para reservar ni para juntar sellos. Una web que se abre con un QR del mostrador sí la usa. La idea sale del reel de TapCard (5 dic): tarjeta de sellos en el celular sin app, sello doble si traes a un amigo y un aviso a las 4 semanas ("¿repasamos ese fade?").
2. **Carrera:** en la búsqueda de empleo del 5 dic (`Perfil profesional/Ofertas de empleo/03`), **React** aparece en 4 de las 10 mejores ofertas, y TypeScript en las remotas en dólares. Marlon no tiene React en el portafolio. Este proyecto lo pone con un backend real, pruebas y despliegue: no es un tutorial.

## Metas
- Una app `web_cliente/` en el monorepo: **Next.js (App Router) + TypeScript estricto**, que consume el backend Spring Boot existente.
- La misma web sirve a todas las verticales: toma el nombre, las palabras y la identidad visual de la vertical (spec 017 y 019). En la barbería se ve Navaja, no lavadero.
- Las pruebas y la entrega dejan evidencia que se puede mostrar en una entrevista: Vitest + Testing Library para componentes y lógica, Playwright para el flujo completo y CI en GitHub Actions.
- Demo pública con la barbería de ejemplo, enlazada desde el portafolio y las hojas de vida.

## No metas
- Reemplazar `admin_web` (el panel del dueño sigue en Flutter).
- Pagos en línea en la web (ya existen en Wompi para planes; se suman después si hace falta).
- Un sistema de diseño nuevo: se traducen los tokens de `design_tokens.dart` a variables CSS.

## Fases (cada una se puede mostrar sola)

### Fase 1 · Landing por negocio (solo React, casi sin backend)
- `/{slug}`: portada del negocio con servicios, horario, ubicación y botón de WhatsApp. Se genera estática (SSG/ISR) y saca buena nota en Lighthouse.
- Backend: un endpoint público de **solo lectura** `GET /api/v1/publico/negocios/{slug}` con el nombre, la vertical y los servicios activos. Pasa por el checklist de `rls-guardian`: el slug resuelve el tenant y no se expone nada más (ni clientes, ni precios internos, ni empleados).
- Movimiento ligado al scroll, como pide la 019 para las apps (Scroll-driven animations o Motion), respetando "reducir movimiento".
- **Listo cuando:** la demo de la barbería está publicada, con Lighthouse ≥ 90 en las cuatro categorías y axe sin errores.

### Fase 2 · Reserva desde la web
- Entrar con el teléfono (el auth existente de cliente) y reservar con `POST /api/v1/agenda/reservas`. "Mis reservas" con `GET .../reservas/mias`.
- Estado del servidor con TanStack Query y formularios con validación (Zod). Los errores del backend se muestran con el mismo texto que en la app.
- **Listo cuando:** Playwright reserva, ve la reserva y la cancela contra el backend de la demo.

### Fase 3 · Tarjeta de sellos (nuevo módulo de backend `loyalty`)
- Un sello por cada reserva **completada**; el dueño define cuántos sellos valen un servicio gratis.
- Referidos: el cliente comparte un enlace y, en la primera reserva completada del amigo, los dos reciben un sello doble.
- Aviso de regreso: si pasan N semanas sin venir (4 por defecto), un aviso por WhatsApp con consentimiento, reutilizando la spec 015.
- La tarjeta en la web, sin app: QR del mostrador → `/{slug}/sellos`. Opcional: "Agregar a la pantalla de inicio" (PWA).
- Backend con las reglas de siempre: agregado `TarjetaDeSellos` sin framework, un caso de uso por operación, evento `ReservaCompletada` consumido de forma idempotente con el outbox existente y RLS en la tabla nueva.
- **Listo cuando:** completar una reserva suma un sello en la web en menos de 5 s, el canje funciona y las pruebas cubren el sello doble y el aviso.

## Decisiones de la Fase 1 (6 dic 2026)
- **Next.js (App Router) + TypeScript estricto con exportación estática** (`output: 'export'`): se publica en GitHub Pages como las otras demos. El build lee los datos del backend (SSG); con `NEGOCIO_FIXTURES=1` usa `web_cliente/fixtures/` (pruebas y CI).
- **npm** en vez de pnpm (pnpm no viene con Node 26 y corepack ya no está incluido).
- Endpoint: `GET /api/v1/publico/negocios/{slug}` en el módulo `scheduling` (ya depende de tenant-management y catalog). Resuelve el slug (solo negocios activos), fija el tenant de ese negocio mientras lee servicios activos y sucursales (la RLS de siempre filtra) y lo restaura al terminar. Devuelve nombre, vertical, horario de agenda, servicios (id, nombre, descripción, duración, precio) y sucursales (nombre y dirección). Slug con formato inválido → 404 sin consultar. Tope de 60 por minuto por IP para todo `/api/v1/publico/` y `Cache-Control: public, max-age=300`.
- Sin botón de WhatsApp todavía: ni el tenant ni la sucursal guardan un teléfono público. Queda para cuando exista ese dato.

## Preguntas abiertas
- Fase 2: la reserva necesita llamadas desde el navegador (CORS hacia el backend) y quizá dejar la exportación estática por Vercel o un servidor Node.

## Cómo se verifica (todas las fases)
`npm run lint && npm run typecheck && npm test && npm run e2e` en verde en CI, más las pruebas de backend del módulo nuevo (Fase 3). La UI se revisa en el navegador a 1920 y 390 px.
