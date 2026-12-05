# Spec 018: Vehículos, checklist e íconos según la vertical

## Estado

En curso (2026-12-05). Paso 2 del plan de barberías. Depende de la spec 017 (vertical del negocio,
`Terminos`, `terminosProvider`, `GET /api/v1/negocio`).

## Contexto

Tras la spec 017 una barbería ya habla de "cortes", pero sigue viendo la pestaña de vehículos, el
selector de vehículo al reservar, la ficha de vehículos en el CRM, un checklist de lavado (exterior,
aspirado, llantas…) y muchos íconos de carro.

## Requisitos

- **Vehículos solo donde la vertical los usa.** `Terminos.usaVehiculos`: lavadero `true`,
  barbería `false`. Con `false`:
  - mobile_app: sin la pestaña "Vehículos" en el cliente (`client_shell`/`client_navigation`), sin
    selector de vehículo ni "Agregar mi vehículo" en la reserva (`booking_screen`,
    `booking_controller` reserva sin vehículo: el backend ya lo acepta desde V22), sin datos de
    vehículo en turnos del empleado (`shifts_screen`) ni en incidencias.
  - admin_web: sin la sección "Vehículos" del cliente en el CRM, sin vehículo/placa en la agenda.
  - No se borra nada en el backend ni en la base: solo no se muestra.
    Incluye las incidencias ya guardadas de tipo daño al vehículo: en barbería no se listan ni se
    ofrecen como categoría.
  - La reserva recarga sus opciones si la vertical del negocio llega después de la primera carga
    (`ref.listen` sobre `usaVehiculos`).
- **Checklist por vertical (backend, módulo `scheduling`).**
  - `ChecklistItemTipo` gana la vertical a la que pertenece (`com.lavadero.tenant.domain.model.Vertical`,
    scheduling ya depende de tenant-management). Los 5 actuales son `LAVADERO`. Nuevos de
    `BARBERIA`: `CONSULTA_ESTILO` ("Consulta de estilo"), `CORTE` ("Corte"), `BARBA` ("Barba y
    perfilado"), `LAVADO_PEINADO` ("Lavado y peinado"), `ESTACION_LIMPIA` ("Estación desinfectada").
  - `GET` del checklist de una reserva devuelve solo los tipos de la vertical del negocio actual.
  - Marcar un tipo de otra vertical → 400 (`ValidationException`).
  - La vertical del negocio actual se obtiene con `ObtenerNegocioActualUseCase` (spec 017), no
    consultando tablas de otro módulo.
  - Sin migración: `checklist_item.tipo` es `varchar(30)` sin `CHECK` (V16); los nombres nuevos
    caben.
- **Íconos.** `Terminos.iconoServicio` (lavadero `Icons.local_car_wash_*`, barbería
  `Icons.content_cut_*`) e `iconoCliente` (lavadero `Icons.directions_car_*`, barbería
  `Icons.person_*`). Se reemplazan los íconos de carro que representan el servicio o la capacidad
  en ambas apps (`directions_car` de capacidad en sucursales → `iconoCliente`). Los íconos de
  pantallas de vehículos no cambian (esas pantallas no se ven en barbería). `car_crash` en
  incidencias → `Icons.report_problem_rounded` para todas las verticales.
- **Textos que quedaban:** `checklist_screen` "Elige un lavado y marca cada tarea al terminarla."
  → `t.servicio`.

## Fuera de este paso

Asistente (`MotorReglas`, sugerencias), mensajes de WhatsApp (`mensaje_sugerido`,
`avisos_whatsapp`), demo, paleta/logo por vertical (paso de diseño).

## Casos borde

- Una reserva de lavadero ya hecha con vehículo: sin cambios.
- Checklist guardado con tipos de lavadero en un negocio que hoy es barbería (no debería existir;
  si existe) → no se devuelve; no se borra.
- Si `/negocio` falla en la app, `terminosProvider` cae a la vertical de compilación (spec 017):
  la UI puede mostrar vehículos en una barbería compilada como lavadero mientras no haya red. Es
  aceptable.

## Verificación

- Backend: prueba unitaria del filtrado por vertical (`ChecklistMapper`/casos de uso con un
  negocio barbería y uno lavadero) y del 400 al marcar un tipo ajeno. `./gradlew check` en verde.
- Flutter: pruebas de widget de `client_shell` (sin pestaña Vehículos con `Terminos.barberia`) y
  de `booking_screen` (sin selector de vehículo). `flutter analyze` 0 y `flutter test` verde en las
  tres carpetas.
- Navegador 1920 y 390 px con una barbería: sin vehículos ni íconos de carro en admin_web.
- Revisión: `architecture-guardian` (scheduling → tenant) y `flutter-reviewer`.
