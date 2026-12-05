# Identidad visual y movimiento por vertical · plan de implementación

> **Para agentes:** sub-skill requerida: superpowers:subagent-driven-development (recomendado) o superpowers:executing-plans, tarea por tarea. Los pasos usan casillas (`- [ ]`).

**Meta:** la barbería se ve con la identidad Navaja (oscura, latón, Bebas Neue) en `admin_web` y `mobile_app`; el lavadero conserva sus colores, y los dos ganan movimiento premium, también ligado al scroll.

**Arquitectura:** una `IdentidadVisual` por vertical (`ThemeExtension`) en `lavadero_core` arma el `ThemeData`; cada app la elige con un `identidadProvider` que sigue la vertical como `terminosProvider`. Las pantallas leen color solo del tema. El movimiento son widgets compartidos en `lavadero_core/lib/src/widgets/`.

**Stack:** Flutter, Riverpod puro (sin codegen). Sin paquetes nuevos.

**Spec:** `docs/specs/019-identidad-por-vertical.md`

## Restricciones globales
- Rama `feat/019-identidad-por-vertical` desde `main`. Sin commits a `main`; el merge lo pide Marlon con un "mergea" explícito.
- CERO `Color(0x...)` fuera de `design_tokens.dart`; CERO `TextStyle(fontSize:)`, `EdgeInsets`/radios mágicos (CLAUDE.md del repo).
- Navaja: canvas `#0E0D0B`, superficie `#17150F`, tarjeta `#211E17`, borde `#3A3222`, primario `#D4AF6A`, CTA `#E2C285`→`#B08A45` con texto `#14110B`, texto `#EDE6D8`. Siempre oscura.
- Todo texto sobre su fondo ≥ 4.5:1 (WCAG AA).
- Entradas ≤ 400 ms en total; nada bloquea un toque; con `MediaQuery.disableAnimations` todo aparece en su estado final sin animar.
- Movimiento de scroll con `CustomScrollView`/slivers y transformaciones ligadas a la posición; nunca `setState` por cuadro sobre la pantalla entera.
- Movimiento global: lavadero y barbería.
- Reutilizar `FadeSlideIn`, `Pressable`, `LavaderoMotion` antes de escribir algo nuevo.

## Foco de revisión
1. Cambio de vertical en caliente (login/logout en `admin_web`): el tema cambia sin reiniciar y sin parpadeo de petróleo. → prueba en Tarea 3.
2. "Reducir movimiento" activado: listas, cifras y cabeceras se ven completas al instante. → pruebas en Tarea 6.
3. Listas largas (agenda con 100+ reservas): el scroll no se traba por el reveal. → prueba de que `ScrollReveal` no reconstruye fuera de su hijo (Tarea 6) y medición en Tarea 8.
4. Un color de marca o neutro fijo que se cuele en una pantalla nueva. → guarda en Tarea 4.
5. Tildes y eñes en Bebas Neue ("CORTE CLÁSICO", "DISEÑO"). → prueba de glifos en Tarea 2.

---

### Tarea 1: `IdentidadVisual` y paleta Navaja

**Archivos:**
- Modificar: `packages/lavadero_core/lib/src/theme/design_tokens.dart` (añadir `abstract final class NavajaColors` con los valores de la spec + variantes semánticas oscuras y texto secundario derivados)
- Crear: `packages/lavadero_core/lib/src/theme/identidad_visual.dart`
- Modificar: `packages/lavadero_core/lib/src/theme/theme.dart` (export)
- Prueba: `packages/lavadero_core/test/theme/identidad_visual_test.dart`, ampliar `test/theme/contraste_test.dart`

**Interfaces — produce:**
```dart
class IdentidadVisual extends ThemeExtension<IdentidadVisual> {
  final Vertical vertical;
  final LinearGradient marca;        // decorativo
  final LinearGradient marcaFuerte;  // lleva texto/ícono encima
  final LinearGradient profundo;     // héroes
  final Color sobreMarca;            // texto sólido sobre los degradados
  final Color sobreMarcaSuave;       // ex onBrandMuted
  final Color exito, alerta, info;
  final Color exitoContenedor, alertaContenedor; // fondos de StatusBadge
  final bool siempreOscura;
  static IdentidadVisual de(Vertical v, Brightness b);
  static IdentidadVisual of(BuildContext context); // Theme.of(context).extension
}
```

- [ ] **Paso 1: pruebas que fallan** — `IdentidadVisual.de(Vertical.barberia, Brightness.dark).siempreOscura == true`; `.marcaFuerte.colors == [NavajaColors.ctaInicio, NavajaColors.ctaFin]`; `IdentidadVisual.de(Vertical.lavadero, Brightness.light).marca == LavaderoGradients.brand` (el lavadero no cambia). En `contraste_test.dart`: para Navaja, ratio ≥ 4.5 en texto/canvas, texto/superficie, textoSecundario/superficie, `#14110B` sobre ambos extremos del CTA, `onPrimary`/primario y cada semántico sobre su contenedor.
- [ ] **Paso 2:** `cd packages/lavadero_core && flutter test test/theme` → FALLA (no existe `IdentidadVisual`).
- [ ] **Paso 3:** implementar `NavajaColors` e `IdentidadVisual` (con `copyWith`/`lerp`; `lerp` puede devolver `this` o `other` según `t < 0.5`).
- [ ] **Paso 4:** `flutter test test/theme` → PASA.
- [ ] **Paso 5:** commit `feat(tema): identidad visual por vertical y paleta Navaja (spec 019)`.

### Tarea 2: tema por vertical y Bebas Neue

**Archivos:**
- Añadir: `packages/lavadero_core/assets/fonts/BebasNeue-Regular.ttf` y `assets/fonts/OFL-BebasNeue.txt` (Google Fonts, OFL); declarar la familia `BebasNeue` en `packages/lavadero_core/pubspec.yaml`
- Modificar: `design_tokens.dart` (`LavaderoTypography.apply(TextTheme base, {String? fuenteTitulares})`: si viene, se aplica solo a `display*` y `headline*`; constante `fuenteNavaja = 'packages/lavadero_core/BebasNeue'`)
- Modificar: `lavadero_theme.dart`
- Prueba: `packages/lavadero_core/test/theme/lavadero_theme_test.dart`

**Interfaces — consume:** `IdentidadVisual.de`. **Produce:**
```dart
typedef TemaVertical = ({ThemeData claro, ThemeData oscuro, ThemeMode modo});
static TemaVertical LavaderoTheme.de(Vertical v);
// lavadero: (light(), dark(), ThemeMode.system) — light()/dark() se conservan
// barbería: (navaja, navaja, ThemeMode.dark)
```
`_themeFrom(ColorScheme, IdentidadVisual, {String? fuenteTitulares})` añade la extensión y la fuente. El `ColorScheme` Navaja: `secondary`, `tertiary` y contenedores derivados del latón y las superficies (nada de aqua).

- [ ] **Paso 1: pruebas que fallan** — `LavaderoTheme.de(Vertical.barberia)`: `modo == ThemeMode.dark`, `oscuro.colorScheme.primary == NavajaColors.laton`, `oscuro.scaffoldBackgroundColor == NavajaColors.canvas`, `oscuro.textTheme.headlineMedium!.fontFamily` contiene `BebasNeue`, `bodyMedium!.fontFamily` contiene `PlusJakartaSans`, `oscuro.extension<IdentidadVisual>()!.vertical == Vertical.barberia`; ningún color del `ColorScheme` Navaja está en `{ocean, oceanBright, aqua, aquaBright, aquaDeep}`. `LavaderoTheme.de(Vertical.lavadero).claro.colorScheme == LavaderoTheme.light().colorScheme`. Prueba de glifos: pintar `Text('CORTE CLÁSICO DISEÑO')` con el `headlineMedium` Navaja en un golden pequeño (`test/theme/goldens/navaja_titular.png`) y revisarlo a ojo una vez.
- [ ] **Paso 2:** `flutter test test/theme` → FALLA.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** `flutter test test/theme --update-goldens` una vez, mirar el PNG (tildes y eñe visibles), luego `flutter test test/theme` → PASA.
- [ ] **Paso 5:** commit `feat(tema): tema por vertical con Bebas Neue para la barbería`.

### Tarea 3: `identidadProvider` y `app.dart` en las dos apps

**Archivos:**
- Modificar: `admin_web/lib/app/di/terminos_provider.dart`, `mobile_app/lib/app/di/terminos_provider.dart` (añadir provider)
- Modificar: `admin_web/lib/app/app.dart`, `mobile_app/lib/app/app.dart`; borrar `app/theme/app_theme.dart` de cada app si queda sin uso
- Prueba: `admin_web/test/app/identidad_provider_test.dart`, `mobile_app/test/app/identidad_provider_test.dart`

**Interfaces — produce:** `final verticalActualProvider = Provider<Vertical>` (misma regla que hoy usa `terminosProvider`; `terminosProvider` pasa a leerlo) y `final temaProvider = Provider<TemaVertical>((ref) => LavaderoTheme.de(ref.watch(verticalActualProvider)))`. `app.dart` pasa `theme: tema.claro, darkTheme: tema.oscuro, themeMode: tema.modo`.

- [ ] **Paso 1: pruebas que fallan** — con `ProviderContainer` y `negocioActualProvider` sobreescrito: negocio barbería → `temaProvider.modo == ThemeMode.dark` y primario latón; luego sobreescrito a `null` (logout) → vuelve a la vertical de compilación. Prueba de widget de `AdminWebApp` con override barbería: `Theme.of(context).extension<IdentidadVisual>()!.vertical == Vertical.barberia` tras `pumpAndSettle`.
- [ ] **Paso 2:** `flutter test test/app` en cada app → FALLA.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** `flutter test` en cada app → PASA.
- [ ] **Paso 5:** commit `feat(tema): las apps eligen el tema por la vertical`.

### Tarea 4: guarda de colores fijos + migración de `admin_web`

**Archivos:**
- Crear: `admin_web/test/guardas/sin_colores_fijos_test.dart`
- Modificar: cada archivo de `admin_web/lib` que use `LavaderoColors.*` o `LavaderoGradients.*` (listar con `grep -rlE "LavaderoColors\.|LavaderoGradients\." admin_web/lib`)

**Regla de migración:** marca y degradados → `IdentidadVisual.of(context)`; neutros (`canvas`, `surface`, `ink*`, `line*`, `white` sobre superficie) → `Theme.of(context).colorScheme`; `success/warning/info` → `IdentidadVisual.exito/alerta/info`; `LavaderoColors.white` sobre degradado → `sobreMarca`; `transparent` → `Colors.transparent`.

- [ ] **Paso 1: prueba que falla** — recorre `lib/**.dart` y falla listando archivo:línea si alguna línea contiene `LavaderoColors.` o `LavaderoGradients.`.
- [ ] **Paso 2:** `cd admin_web && flutter test test/guardas` → FALLA con la lista.
- [ ] **Paso 3:** migrar hasta vaciar la lista.
- [ ] **Paso 4:** `flutter analyze` en 0 y `flutter test` → PASA.
- [ ] **Paso 5:** commit `refactor(admin_web): colores desde el tema de la vertical`.

### Tarea 5: guarda + migración de `mobile_app`, widgets de `lavadero_core`, logo e íconos

**Archivos:**
- Crear: `mobile_app/test/guardas/sin_colores_fijos_test.dart` (misma regla que Tarea 4); en `lavadero_core`, `test/guardas/sin_colores_fijos_test.dart` sobre `lib/src/widgets/`
- Modificar: archivos de `mobile_app/lib` y `packages/lavadero_core/lib/src/widgets/` con lecturas directas
- Modificar: `packages/lavadero_core/lib/src/vertical/terminos.dart` (añadir `final IconData iconoMarca;` lavadero `Icons.water_drop_rounded`, barbería `Icons.content_cut_rounded`), `widgets/lavadero_logo.dart` (usa `iconoMarca` y `IdentidadVisual.marca`; recibe `Terminos`), `widgets/servicio_visual.dart` (ícono por defecto desde `Terminos.iconoServicio`), `admin_web/lib/features/assistant/assistant_screen.dart:220`

- [ ] **Paso 1: pruebas que fallan** — las dos guardas; en `terminos_test.dart`: `Terminos.de(Vertical.barberia).iconoMarca == Icons.content_cut_rounded`; prueba de widget: `LavaderoLogo` con `Terminos` de barbería no contiene `Icons.water_drop_rounded`.
- [ ] **Paso 2:** `flutter test` en `mobile_app` y `lavadero_core` → FALLA.
- [ ] **Paso 3:** migrar e implementar.
- [ ] **Paso 4:** `flutter analyze` en 0 y `flutter test` en las tres librerías → PASA. `grep -rn "water_drop" admin_web/lib mobile_app/lib packages/lavadero_core/lib` solo aparece en `terminos.dart` y `servicio_visual.dart` de lavadero.
- [ ] **Paso 5:** commit `refactor: mobile_app y widgets sin colores fijos; logo e íconos por vertical`.

### Tarea 6: piezas de movimiento ligado al scroll

**Archivos:**
- Crear en `packages/lavadero_core/lib/src/widgets/`: `scroll_reveal.dart`, `cabecera_colapsable.dart`, `parallax_heroe.dart`, `conteo_animado.dart`; exportar en `widgets.dart`
- Modificar: `design_tokens.dart` (`LavaderoMotion`: añadir `revealDistancia = 24.0`, `revealDuracion = Duration(milliseconds: 360)`, `conteoDuracion = Duration(milliseconds: 900)`, `parallaxFactor = 0.35`)
- Prueba: `packages/lavadero_core/test/widgets/movimiento_test.dart`

**Interfaces — produce:**
```dart
ScrollReveal({required Widget child, int index = 0})        // dentro de un Scrollable: opacidad/desplazamiento/escala 0.96→1 según cuánto ha entrado en el viewport; escalona por index como FadeSlideIn
CabeceraColapsable({required String titulo, Widget? subtitulo, Widget? fondo, double altoExpandido = 220}) // sliver: título grande (headlineLarge) que escala y se desplaza hasta titleLarge al colapsar
ParallaxHeroe({required Widget child, double alto = 280})   // sliver/box: el fondo se mueve a parallaxFactor del scroll
ConteoAnimado({required num valor, required String Function(num) formato, TextStyle? estilo}) // cuenta de 0 al valor al aparecer, cifras tabulares
```
Cada pieza lee la posición con `Scrollable.of(context).position` + `AnimatedBuilder`/`Flow`/`Transform` (pintado, no layout) y, si `MediaQuery.disableAnimationsOf(context)`, pinta el estado final.

- [ ] **Paso 1: pruebas que fallan** — (a) `ConteoAnimado(valor: 35000)` muestra el texto final tras `pump(conteoDuracion)`; con `disableAnimations: true` lo muestra en el primer `pump`. (b) `ScrollReveal` fuera de pantalla en un `ListView` de 100 ítems: opacidad 0 antes de hacer scroll, 1 tras `drag` y `pumpAndSettle`; con `disableAnimations` opacidad 1 sin scroll. (c) `CabeceraColapsable`: tras arrastrar 300 px, la escala del título es < 1. (d) un hijo de `ScrollReveal` con contador de builds no se reconstruye al hacer scroll (solo cambia su transformación).
- [ ] **Paso 2:** `flutter test test/widgets/movimiento_test.dart` → FALLA.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** → PASA.
- [ ] **Paso 5:** commit `feat(movimiento): reveal, cabecera colapsable, parallax y conteo ligados al scroll`.

### Tarea 7: aplicar el movimiento en las pantallas principales

**Archivos (modificar):**
- `mobile_app/lib/features/client/catalog/catalog_screen.dart`: `CustomScrollView` con `CabeceraColapsable` (o `ParallaxHeroe` con el degradado `profundo` de la identidad) y servicios en `ScrollReveal`.
- `mobile_app/lib/features/client/booking/booking_screen.dart` y `.../reservations/presentation/my_reservations_screen.dart`: `ScrollReveal` en tarjetas, `Pressable` en las tocables.
- `admin_web/lib/features/dashboard/dashboard_screen.dart`: `ConteoAnimado` en las `StatCard`, `ScrollReveal` en bloques.
- `admin_web/lib/features/agenda/agenda_screen.dart`: `ScrollReveal` en las reservas.
- Donde ya haya `FadeSlideIn` dentro de un scroll, reemplazar por `ScrollReveal`.

- [ ] **Paso 1:** pruebas de widget existentes de esas pantallas siguen pasando; añadir una por app: la pantalla principal con `disableAnimations: true` muestra todos sus textos sin `pumpAndSettle` extra.
- [ ] **Paso 2:** implementar.
- [ ] **Paso 3:** `flutter analyze` en 0 y `flutter test` en las tres → PASA.
- [ ] **Paso 4:** commit `feat(movimiento): pantallas principales con movimiento de scroll`.

### Tarea 8: verificación visual y de fluidez

- [ ] **Paso 1:** `flutter run -d chrome --dart-define=VERTICAL=barberia` en `admin_web` y `mobile_app`; capturas con Playwright a 1920 y 390 px de: login, dashboard, agenda, catálogo, reserva, mis reservas. Lo mismo con `VERTICAL=lavadero`.
- [ ] **Paso 2:** comparar lavadero con capturas de `main`: mismos colores y marca (solo cambia el movimiento). Barbería: ninguna gota, aqua ni petróleo.
- [ ] **Paso 3:** skills `review-animations` y `animation-performance` sobre el diff; perfil en modo profile de la agenda con 100 reservas: sin cuadros > 16 ms al hacer scroll.
- [ ] **Paso 4:** skill `ux-audit` en los dos nichos; arreglar hallazgos; `flutter-reviewer` sobre todos los `.dart` cambiados.
- [ ] **Paso 5:** pegar salida de `flutter analyze` y `flutter test` de las tres librerías en el PR; abrir PR (sin merge).
