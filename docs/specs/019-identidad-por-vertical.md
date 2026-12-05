# Spec 019 · Identidad visual y movimiento por vertical

5 de diciembre de 2026 · paso 3 del plan de barberías (`Desktop/Proyectos/Nuevas aplicaciones - análisis de nichos.md`).

## Por qué
Marlon quiere que cada nicho se vea propio y "súper premium", con movimiento, en el panel web (`admin_web`) y en la app (`mobile_app`). Hoy la barbería sale con la identidad del lavadero (gota, azul petróleo, aqua) y eso la hace ver como un lavadero renombrado. Las palabras ya cambian por vertical (spec 017, `terminosProvider`); el aspecto no.

## Metas
- La vertical `barberia` usa la identidad **Navaja** en las dos apps; `lavadero` conserva "Agua fresca" sin cambios visibles.
- En la barbería no aparece ningún color, degradado, ícono ni logo del lavadero.
- Movimiento premium compartido: entrada escalonada de listas y tarjetas, respuesta física al tocar (botones y tarjetas), transición entre pantallas.
- **Movimiento ligado al desplazamiento** (pedido de Marlon, 5 dic): al hacer scroll la app se mueve, como las webs de referencia que vio (reels de Scroll Craft/MotionSites en `Desktop/Proyectos/Ingeniería con IA - recopilación.md`, #13). Ejemplos: cabecera que se encoge y cambia de escala al bajar, héroe con parallax, tarjetas que aparecen y se asientan al entrar en pantalla, cifras del panel que cuentan al aparecer. Meta de sensación: "se ve costoso", no como las webs genéricas hechas con IA.
- Añadir una vertical futura (salones, talleres) = escribir una identidad nueva, sin tocar pantallas.

## No metas
- Rediseñar la estructura de las pantallas (layout, navegación): cambia la piel y el movimiento, no el contenido.
- Landing y guion de venta (paso 6) y demo de barbería (paso 4): Marlon los quiere, van como specs propias justo después de esta.
- Modo claro para la barbería.
- Gestos nuevos (deslizar para cancelar, etc.): quedan para otra spec si hacen falta.

## Anti-metas (fallaría aunque funcione)
- Una gota, un aqua o un petróleo visible en cualquier pantalla de la barbería.
- Animaciones que traban (menos de 60 fps en un Android de gama media) o que retrasan una tarea: nada bloquea un toque; entradas ≤ 400 ms en total.
- Texto que no pasa WCAG AA (4.5:1) sobre los fondos o el dorado.
- Ignorar "reducir movimiento" del sistema.
- Que el lavadero cambie de colores o marca después del cambio (sí gana el movimiento nuevo, decidido por Marlon).

## Identidad Navaja (decidida por Marlon)
Siempre oscura (la barbería ignora `ThemeMode.system`).

| Rol | Color |
|---|---|
| Fondo (canvas) | `#0E0D0B` negro cálido |
| Superficie | `#17150F` |
| Superficie elevada / tarjeta | `#211E17`, borde `#3A3222` |
| Primario (latón) | `#D4AF6A` |
| Degradado del CTA | `#E2C285` → `#B08A45`, texto `#14110B` |
| Texto | `#EDE6D8` |
| Texto secundario | derivar de `#EDE6D8` con contraste ≥ 4.5:1 sobre `#17150F` |

- Títulos y cifras grandes: **Bebas Neue** (licencia OFL), empaquetada como asset de `lavadero_core` igual que Plus Jakarta Sans (sin red). Cuerpo de texto: Plus Jakarta Sans.
- Semánticos (éxito, alerta, error): los actuales, ajustados solo si no contrastan sobre `#17150F`.
- Logo: un monograma o navaja sencilla dibujada en latón (no la gota). Íconos de servicio y del asistente: tijeras o navaja en lugar de `water_drop`.
- Referencia visual aprobada: maqueta "A · Navaja" (`barberia-direcciones.html`, sesión del 5 dic).

## Enfoque
Considerados:
1. **Identidad por vertical dentro del tema compartido (elegido).** `lavadero_core` define una identidad por vertical; `LavaderoTheme` arma el `ThemeData` desde ella; las apps la eligen con la vertical, como `terminosProvider`. Las pantallas dejan de leer `LavaderoColors`/`LavaderoGradients` de marca y leen el tema.
2. Solo cambiar el `ColorScheme` por vertical: rápido, pero los degradados y los usos directos (unos 18 archivos) seguirían mostrando petróleo. Descartado: incumple la anti-meta principal.
3. Una app o flavor por nicho: bifurca el código, contradice "dos motores, varias caras", y el panel web recibe la vertical con la sesión, no al compilar. Descartado.

## Decidido
- La identidad sale de la vertical: la del negocio con sesión; sin sesión, la de compilación (`Vertical.deCompilacion`), igual que `terminosProvider`.
- La barbería es siempre oscura; el lavadero sigue con claro/oscuro del sistema.
- El movimiento es global (lavadero y barbería), no parte de la identidad.
- El movimiento de scroll se hace con `CustomScrollView`/slivers y transformaciones ligadas a la posición del scroll; nada se anima con `setState` por cuadro en la pantalla entera.
- Movimiento sin paquetes nuevos: solo lo que trae Flutter (animaciones implícitas, `AnimationController`).
- El movimiento respeta `MediaQuery.disableAnimations`.

## Llamadas del diseñador (revisar)
- **Todas** las lecturas de color en pantallas pasan por el tema o por la extensión de la identidad, no solo las de marca: los neutros de `LavaderoColors` son de modo claro y romperían la barbería oscura. La regla de guarda prohíbe cualquier `LavaderoColors.*`/`LavaderoGradients.*` fuera de `lavadero_core/lib/src/theme` (y de los widgets de `lavadero_core` que ya lo lean del tema).
- `app.dart` de cada app observa un `identidadProvider` (vertical de la sesión; sin sesión, la de compilación) y pasa `theme`, `darkTheme` y `themeMode` desde ahí: la barbería fuerza `ThemeMode.dark`. Login y splash usan la de compilación; el tema cambia en caliente al iniciar o cerrar sesión.
- Semánticos (éxito, alerta, error) y contenedores de `StatusBadge`/`ErrorBanner`: la identidad Navaja trae sus propias variantes oscuras, derivadas por el constructor; la prueba de contraste cubre cada par texto/fondo que la identidad define.
- Roles sin color en la maqueta (`secondary`, `tertiary`, contenedores, chips, selección, foco): se derivan del latón y de las superficies; nada de aqua. Se validan a ojo en la revisión a 1920/390 px.
- Bebas Neue solo para `display*` y `headline*` (y títulos grandes de pantalla); cuerpo, etiquetas y cifras siguen en Plus Jakarta Sans (cifras tabulares). Se empaqueta con su `OFL.txt` en `lavadero_core/assets/fonts/`.

## Estado actual (lo que toca)
- `packages/lavadero_core/lib/src/theme/design_tokens.dart`: único archivo con `Color(0x…)`; `LavaderoColors`, `LavaderoGradients`, `LavaderoTypography` fijos.
- `packages/lavadero_core/lib/src/theme/lavadero_theme.dart`: `light()`/`dark()` con esquemas fijos.
- `admin_web/lib/app/theme/app_theme.dart`, `mobile_app/lib/app/theme/app_theme.dart` y los `app.dart` (`themeMode: ThemeMode.system`).
- Unos 18 archivos usan colores o degradados de marca directo (`ocean`, `aqua`, `oceanDeep`, `aquaBright`, `onBrandMuted`, `brand`, `brandStrong`, `deep`) y unas 44 lecturas más usan neutros fijos de modo claro (`canvas`, `surface`, `ink`, `line*`).
- `packages/lavadero_core/lib/src/widgets/lavadero_logo.dart`, `servicio_visual.dart` (`water_drop_rounded`), `admin_web/.../assistant_screen.dart` (`IconBadge(water_drop)`).
- `Terminos` ya trae íconos por vertical (`iconoServicio`, `iconoCliente`).
- Hay animaciones sueltas en unas 10 pantallas; ninguna pieza de movimiento compartida.

## Cómo se verifica
- Pruebas en `lavadero_core`: cada vertical produce su tema (primario, fondo, brillo oscuro para barbería); prueba de contraste de los pares texto/fondo de Navaja (≥ 4.5:1).
- Prueba o chequeo que impide `LavaderoColors.<color de marca>`/`LavaderoGradients.*` fuera de `lavadero_core/lib/src/theme` (o un lint/grep en CI).
- `flutter analyze` en 0 y pruebas en verde en las tres librerías.
- Navegador a 1920 y 390 px: panel y app con `VERTICAL=barberia` y `VERTICAL=lavadero`; capturas antes/después del lavadero sin diferencias de color ni de marca (el movimiento sí cambia).
- Revisión de movimiento (`review-animations`, `animation-performance`) y `ux-audit` al final.

## Queda al constructor
- Forma exacta de la identidad (clase con `ThemeExtension`, campos, nombres).
- Cómo se dibuja el logo Navaja y qué íconos de Material usar para tijeras/navaja.
- Curvas y duraciones concretas dentro de los límites de arriba.
- Orden de migración de los 22 archivos.
