# Spec 017: Verticales del negocio (la "cara" del motor de citas)

## Estado

En curso (2026-12-02). Paso 1 del plan de barberías
(`~/Desktop/Proyectos/Nuevas aplicaciones - análisis de nichos.md`).

## Contexto

El motor (negocio, sucursal, catálogo, reserva, agenda) ya es genérico, pero los textos y el negocio
asumen un lavadero. Para vender la misma plataforma a barberías sin bifurcar el código, cada negocio
declara su **vertical** y las apps toman sus palabras de un diccionario por vertical.

## Requisitos

- **Vertical del negocio:** `LAVADERO` o `BARBERIA`. Todo negocio existente queda en `LAVADERO`.
  No se agrega `TALLER` hasta que exista su diccionario.
- **Alta self-service:** el formulario de registro del dueño deja elegir la vertical; si no llega,
  `LAVADERO`. Un valor desconocido → 400.
- **Consulta:** `GET /api/v1/negocio` (autenticado, cualquier rol) devuelve `{id, slug, nombre,
  vertical}` del negocio del token; 404 para SUPER_ADMIN, que no tiene negocio. La búsqueda pública
  `GET /api/v1/tenants?query=` también incluye `vertical`. Nada sensible (ni NIT, ni plan, ni
  estado). No se usa el slug porque en Flutter vive solo en memoria: tras recargar con la sesión
  restaurada es `null`.
- **Diccionario en `lavadero_core`:** un `Terminos` por vertical con las palabras que cambian
  (negocio, servicio, empleado, frase de bienvenida…). Sin traducciones ni archivos ARB: es una
  clase Dart con constantes.
- **Qué vertical usa la app:**
  - Antes del login (buscar negocio, login, registro): la vertical por defecto de la compilación,
    `--dart-define=VERTICAL=barberia` (por defecto `lavadero`).
  - En el móvil, tras elegir negocio en la búsqueda: la de ese negocio.
  - Con sesión: la del negocio, leída una vez de `GET /negocio`. Si falla, la de la compilación
    (nunca se bloquea la app por esto).
- **Textos que pasan al diccionario:** los que ve cualquier vertical (negocio, servicio, empleado,
  bienvenida, dashboard, catálogo, inventario, incidencias, sucursales, reservas, registro/login).
- **Fuera de este paso:**
  - Vehículos, placa y checklist de lavado → paso 2 (se ocultan o se configuran por vertical).
  - Asistente (`MotorReglas`, sugerencias), mensajes de WhatsApp sugeridos y demo → paso 3.
  - Pantallas de plataforma (SUPER_ADMIN): pasan a "negocios", texto fijo, sin diccionario.
  - URLs, correos y claves del demo no se tocan.

## Diseño

- **V30** (`tenant-management`): `ALTER TABLE tenant ADD COLUMN vertical VARCHAR(20) NOT NULL
  DEFAULT 'LAVADERO'` + `CHECK (vertical IN ('LAVADERO','BARBERIA'))`. `tenant` es raíz de
  plataforma sin RLS (V1): no cambia ninguna política. Sin índice (no se filtra por vertical).
- **Dominio:** enum `Vertical` en `tenant.domain.model`; `Tenant` lo exige no nulo.
  `Tenant.nuevo(...)` sin vertical sigue existiendo y usa `LAVADERO` (no se tocan los tests que lo
  usan).
- **Aplicación:** `TenantResumenDto` y `CrearTenantCommand` llevan `vertical`;
  `OnboardingTenantCommand` también. `ObtenerTenantPorSlugUseCase` ya existe y se reutiliza.
- **REST:** `TenantController` agrega `GET /api/v1/negocio` con `ObtenerNegocioActualUseCase`
  (`TenantContext`, solo lectura). `SecurityConfig` no cambia: exige autenticación.
- **Flutter:**
  - `packages/lavadero_core/lib/src/vertical/`: `Vertical` (enum + `fromApi`) y `Terminos`
    (`Terminos.de(Vertical)`), exportados desde `lavadero_core.dart`.
  - `TenantSummary` gana `vertical` (opcional al parsear: `LAVADERO` si no viene, por compatibilidad
    con un backend viejo). `TenantRepository.negocioActual()`.
  - Cada app tiene un `terminosProvider` (Riverpod `Provider`/`FutureProvider` a mano, sin codegen)
    que resuelve la vertical según la regla de arriba. Las pantallas leen
    `ref.watch(terminosProvider)`.

## Casos borde

- SUPER_ADMIN o error de red: `GET /negocio` falla → la app usa la vertical de la compilación.
- Cerrar sesión y entrar a otro negocio → el provider se recalcula porque depende de la sesión.
- Backend viejo sin `vertical` en JSON → `LAVADERO`.
- Mayúsculas/minúsculas: la API usa `LAVADERO`/`BARBERIA`; el `--dart-define` acepta minúsculas.

## Verificación

- Backend: pruebas de dominio (`Tenant` sin vertical → error; `nuevo` por defecto `LAVADERO`),
  `ObtenerNegocioActualUseCase` (con negocio → su vertical; sin negocio → 404), onboarding con y
  sin `BARBERIA` (integración contra Postgres con V30) y validación de un valor inválido.
  `./gradlew check` en verde.
- Flutter: prueba de `Terminos`/`Vertical.fromApi` y de `TenantSummary.fromJson` sin `vertical`.
  `flutter analyze` en 0 en las tres carpetas, `flutter test` en verde.
- Navegador a 1920 y 390 px: admin_web y mobile_app con `VERTICAL=barberia` no muestran "lavadero"
  ni "lavado" fuera de lo excluido arriba (comprobación con `grep` de las cadenas que quedan).
- `architecture-guardian`, `rls-guardian` (por la migración) y `flutter-reviewer` antes del PR.
