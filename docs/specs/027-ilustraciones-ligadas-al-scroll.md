# Spec 027 · Tijeras, máquina y navaja ilustradas, ligadas al scroll

6 de diciembre de 2026 · reemplaza los puntos 1 y 2 de la spec 026 (entrada con video y secuencia de cuadros).

## Por qué
Marlon vio la v2 en local y no le gustó: "la máquina se mueve muy rápido". Los dos videos de stock (`hero.mp4` en loop y los 90 cuadros del fade) tienen el ritmo de quien los grabó, no el del usuario. Pidió diseño propio, con tijeras y máquina que se muevan mientras hace scroll, "algo de mucha calidad". Eligió **ilustración propia** frente a fotos más lentas.

## Reglas
- **Nada se mueve solo.** Fuera de la entrada del texto al cargar (ya existe), cada movimiento depende del scroll. Sin loops.
- **Suave en todo dispositivo.** El progreso del scroll se suaviza (scrub con inercia), así en móvil sin Lenis tampoco salta.
- **Vector y canvas, sin fotos.** Las herramientas son SVG en línea con degradados de metal y dorado; el pelo se dibuja en `<canvas>`. Nada de medios pesados.
- **Paleta Navaja** (`[data-tema='navaja']`): fondo `#0e0d0b`, dorado `#d4af6a`, crema `#ede6d8`.

## Qué hace
1. **Entrada.** Fondo oscuro con un foco cálido. Titular a la izquierda (como hoy) y a la derecha unas tijeras grandes, abiertas, con un hilo dorado entre las hojas. Al bajar: las tijeras giran despacio, se cierran y cortan el hilo, cuyas dos mitades caen. En 390 px las tijeras van arriba a la derecha, más pequeñas, detrás del texto.
2. **El oficio (sección fija, ~5 pantallas).** Una nuca ilustrada: piel, cuello y cientos de cabellos dibujados uno a uno, con luz de borde dorada. Los 4 capítulos de texto se mantienen:
   - **01 Marcamos la línea:** se dibuja la línea del contorno en dorado; la máquina entra desde abajo.
   - **02 Degradado a máquina:** la máquina recorre la nuca de izquierda a derecha en pasadas verticales; detrás de ella el pelo queda en degradado (corto abajo, largo arriba).
   - **03 Detalle a navaja:** sale la máquina y una navaja recorre el contorno; la línea brilla.
   - **04 Tu estilo, listo:** las herramientas salen y un brillo dorado pasa por el corte terminado.
   - Barra de progreso fina, como hoy.
3. **Reduced motion.** Sin movimiento: la entrada muestra las tijeras quietas; el oficio muestra el corte terminado una vez y los 4 capítulos en lista.

## Casos borde
- Cambio de tamaño de ventana: se recalcula el canvas (DPR máximo 2) sin perder el progreso.
- Sin JavaScript: se ven el titular, las tijeras (SVG estático) y el texto de los capítulos.

## Cómo se verifica
- `npm run lint && npm run typecheck && npm test && NEGOCIO_FIXTURES=1 npm run build && npm run e2e` en verde, con axe sin violaciones.
- Revisión en el navegador a 1920 y 390 px, recorriendo el scroll.
- Los medios de stock ya no se usan: `hero.mp4`, `hero.jpg` y `fade/` quedan fuera de la página (borrarlos es decisión aparte).
