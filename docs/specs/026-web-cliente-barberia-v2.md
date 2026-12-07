# Spec 026 · Web del cliente v2 para barberías (cinematográfica e interactiva)

6 de diciembre de 2026 · reemplaza el diseño de la Fase 1 de la spec 020 para la vertical barbería.

## Por qué
Marlon rechazó la v1 publicada en `lavadero-demo/web/`. Tenía dos problemas: la URL decía "lavadero" para una barbería, y la página era "muy fija, solo imágenes". Sus referencias fueron dos reels:
- **Tatuajes, "The Ink Experience":** video cinematográfico de entrada y un configurador 3D donde el cliente juega con el producto.
- **Café, "Bemium":** una animación que avanza con el scroll, como si uno controlara un video, dividida en capítulos.

Decisiones de Marlon:
- La secuencia de scroll sale de un **video de stock gratis**.
- El juguete interactivo es **"Arma tu corte" y termina en la reserva**.
- La web se publica **bajo `navaja-site`**.

## Qué hace (una página por negocio de vertical BARBERIA)
URL: `https://marlon-trujillo-jaramillo.github.io/navaja-site/<ruta>/`. La `ruta` es el nombre del negocio convertido en slug; para el demo, `navaja-barber-studio`. Solo se generan los negocios BARBERIA. La v1 del lavadero deja de publicarse.

1. **Entrada cinematográfica, en pantalla completa.**
   - Video en loop, sin sonido y `playsinline`, de una barbería en penumbra (`hero.mp4`, ≤ 3 MB, más un póster `hero.jpg`).
   - Encima: nombre del negocio, un titular en serif grande y un CTA "Arma tu corte".
   - El texto entra palabra por palabra.
   - Con `prefers-reduced-motion` solo se muestra el póster.
2. **El fade, capítulo por capítulo (scroll que controla el video).**
   - Una sección fija de unas 4 pantallas de alto con un `<canvas>` que dibuja el cuadro N de una secuencia según el progreso del scroll.
   - La secuencia tiene unos 90 cuadros WebP: 1280 px en escritorio y 720 px en móvil.
   - Hay 3 o 4 capítulos de texto, que entran y salen sin encimarse: "Marcamos la línea", "Degradado a máquina", "Detalle a navaja", "Tu estilo, listo".
   - Barra de progreso fina.
   - Carga: los cuadros se cargan al acercarse; mientras tanto se ve el primero.
   - Con `prefers-reduced-motion` se ve un cuadro fijo por capítulo.
3. **Servicios.** Tarjetas con los datos reales del API: nombre, descripción, duración y precio en COP. Al pasar el puntero cambia la iluminación o la tarjeta se inclina; al tocarla en móvil, se hunde.
4. **Arma tu corte (el juguete).**
   - **Opciones:** Fade (sin fade, bajo, medio, alto), Arriba (clásico, texturizado), Barba (sin barba, perfilada, completa) y Extras (diseño o líneas, afeitado con toalla).
   - **Dibujo:** una ilustración SVG de lineart dorado, de una cabeza de perfil por capas, cambia en vivo con cada opción. La transición es suave.
   - **Antes y después:** un control que se arrastra con el mouse o el dedo y pasa de la cabeza "antes" (pelo crecido) a la elegida.
   - **Resumen en vivo:** la duración y el precio salen de los servicios reales del negocio. El mapeo opción → servicio se configura por nombre en el contenido de la vertical; si un servicio no existe, la opción no aparece.
   - **Horarios:** "Ver horarios" muestra los días (hoy y los 6 siguientes) y los **horarios libres reales** del servicio principal. Llama a `GET {API}/api/v1/publico/negocios/{slug}/horarios-libres?servicioId=&fecha=` desde el navegador.
   - **Reservar:** al elegir una hora, el CTA abre WhatsApp (`wa.me/<NEGOCIO_WHATSAPP>`) con un mensaje armado. Ejemplo: "Hola, quiero reservar Fade medio + barba perfilada el sáb 13 dic a las 10:00".
   - **Sin número:** si no hay `NEGOCIO_WHATSAPP`, el CTA dice "Reserva en la app". La reserva dentro de la web es la Fase 2 de la spec 020.
5. **Visítanos.** Horario, sucursal con mapa y, si hay dirección, el enlace "Cómo llegar".
6. **Pie.**

Estilo:
- **Paleta:** la de la landing de Navaja. Canvas #0E0D0B, superficie #17150F, tarjeta #211E17, línea #3A3222, dorado #D4AF6A (claro #E2C285, oscuro #B08A45), texto #EDE6D8 y texto suave #B5AC9B.
- **Tipografía:** serif de lujo para los titulares (Cormorant Garamond, OFL, con `next/font/google`, que la incluye en el build) y Plus Jakarta Sans para el cuerpo.
- **Contraste:** AA en todo el texto.
- **Movimiento:**
  - Se usa GSAP + ScrollTrigger (licencia gratuita de GSAP, apta para uso comercial). Lenis (MIT) da el scroll suave en escritorio; en dispositivos táctiles queda desactivado.
  - Solo se animan transform y opacity.
  - Todo se apaga con `prefers-reduced-motion`.

## Reglas y casos borde
- **Disponibilidad pública:**
  - Solo se consultan días de hoy a +13, en la zona de Bogotá. Fuera de ese rango, 400.
  - El `servicioId` debe ser un servicio activo de ese negocio; si no, 404. Las mismas reglas aplican a un slug inválido.
  - La respuesta trae solo instantes, ningún dato de personas.
  - Usa el tope de 60/min por IP de `/api/v1/publico/` y `Cache-Control: public, max-age=60`.
- **Sucursal:** se usa la principal, la primera de `listarSucursales`.
- **Errores en el navegador:** si el API falla o no responde, la web muestra "No pudimos cargar los horarios" con un botón para reintentar, y el resto de la página funciona.
- **Peso:** la página inicial pesa ≤ 1,5 MB sin el video; los cuadros se cargan perezosamente. No hay saltos de layout (CLS < 0,1).
- **Medios y licencia:** videos de Pexels (licencia Pexels: gratis, uso comercial, sin atribución obligatoria). El origen va en `public/medios/ORIGEN.md`: 9738001 en la entrada y 34039157 en la secuencia. `scripts/preparar-medios.sh` genera los medios con ffmpeg a partir de los originales, que no se versionan.

## Backend
`GET /api/v1/publico/negocios/{slug}/horarios-libres?servicioId={uuid}&fecha={yyyy-MM-dd}` devuelve `List<Instant>`. Se implementa así:
- En `scheduling`: caso de uso `ObtenerHorariosLibresPublicosUseCase`, que sigue el patrón de `ObtenerNegocioPublicoUseCase`. Fija y restaura el `TenantContext`, valida el slug y el rango de fechas, toma la sucursal principal y delega en `BuscarHorariosLibresUseCase`.
- `SecurityConfig` ya permite `GET /api/v1/publico/negocios/*`. Hay que agregar `/api/v1/publico/negocios/*/horarios-libres`.
- CORS: el origen `https://marlon-trujillo-jaramillo.github.io` ya está permitido en Render; verificarlo.

## Cómo se verifica
- **Backend:**
  - Prueba unitaria del caso de uso: el tenant está fijado durante la lectura y se restaura al terminar, también si falla; fecha fuera de rango → 400; slug inválido → 404.
  - Prueba del filtro de seguridad.
  - Build completo en verde.
- **Web:**
  - `npm run lint && npm run typecheck && npm test && npm run e2e`, con axe en 0 a 1920 y 390 px.
  - Pruebas Vitest del mapeo opción → servicio y del armado del mensaje de WhatsApp.
  - En e2e: el configurador cambia el precio, se arrastra el antes y después, se ven los horarios (fixtures) y el CTA lleva el texto correcto.
- **En el navegador:** grabación de cuadros de la secuencia al hacer scroll a 1920 y 390 px, y Lighthouse de rendimiento ≥ 85 en móvil.
