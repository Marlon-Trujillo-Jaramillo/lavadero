# Spec 022 · Empleado asignado a la reserva y comisiones

5 de diciembre de 2026 · paso 5 del plan de barberías (`Desktop/Proyectos/Nuevas aplicaciones - análisis de nichos.md`). Sirve igual a lavaderos ("lavador") y barberías ("barbero").

## Por qué
Las barberías reparten la plata por barbero, y hoy lo hacen a mano: la reserva no sabe quién atendió (`reserva` no tiene `empleado_id`) y no existe nada de comisiones. El cliente de barbería además quiere elegir a su barbero.

## Decidido por Marlon (5 dic)
- **Comisión = porcentaje por empleado** (p. ej. 50 %) sobre el precio cobrado de cada servicio completado.
- **El cliente elige** barbero o "cualquiera". Si elige uno, solo ve los horarios libres de ese barbero. El dueño puede reasignar. Si la reserva llega sin empleado, queda asignada al **empleado** (rol `EMPLEADO`) que la inicia.

## Reglas
1. `reserva.empleado_id` es opcional. Si viene, el empleado es `EMPLEADO`, está `ACTIVO` y pertenece a la sucursal de la reserva; si no, 404 (no confirma que exista).
2. Un empleado no atiende dos reservas activas solapadas: crear o reasignar a uno ocupado responde 400 "Esa persona ya tiene una cita a esa hora. Elige otro horario u otra persona.". La capacidad de la sucursal se sigue validando igual que hoy. Ambas validaciones corren bajo el bloqueo de agenda de la sucursal que ya existe.
3. Reasignar: solo `ADMIN_SUCURSAL` (su sucursal) y `ADMIN_TENANT`, solo en `PENDIENTE` o `EN_PROGRESO`. `empleadoId: null` deja la reserva sin asignar.
4. Iniciar sin empleado: si quien inicia tiene rol `EMPLEADO` y está libre a esa hora, queda asignado. Si ya tiene otra cita que se cruza, la reserva inicia igual pero queda sin asignar (el dueño la reasigna). Un admin que inicia no se asigna.
5. Al **completar**, se congela en la reserva el porcentaje vigente del empleado (`reserva.comision_porcentaje`), como ya se congela el precio. Cambiar el porcentaje después no cambia comisiones pasadas. Sin empleado, queda nulo.
6. Comisión de una reserva = `precio × porcentaje / 100`, redondeada al peso (HALF_UP). El precio es el cobrado (con promoción), no el de lista.
7. El porcentaje vive en el empleado (`usuario.comision_porcentaje`, 0–100, dos decimales, por defecto 0). Lo cambia `ADMIN_TENANT` o el `ADMIN_SUCURSAL` de su sucursal.
8. El cliente solo ve `id` y `nombre` de los empleados de una sucursal: nada de correo, estado ni porcentaje.

## API
| Método | Ruta | Quién | Qué |
|---|---|---|---|
| GET | `/api/v1/agenda/profesionales?sucursalId=` | cualquier usuario del tenant | `[{id, nombre}]` de empleados activos de la sucursal, por nombre |
| GET | `/api/v1/agenda/horarios-libres?sucursalId=&servicioId=&fecha=&empleadoId=` | cualquier usuario del tenant | horarios de inicio libres (caso de uso existente + filtro por empleado) |
| POST | `/api/v1/agenda/reservas` | `CLIENTE` | acepta `empleadoId` opcional |
| PATCH | `/api/v1/agenda/reservas/{id}/empleado` | `ADMIN_SUCURSAL`, `ADMIN_TENANT` | body `{empleadoId}` (nulo = sin asignar) |
| PATCH | `/api/v1/empleados/{id}/comision` | `ADMIN_TENANT` o su `ADMIN_SUCURSAL` | body `{porcentaje}` 0–100 |
| GET | `/api/v1/agenda/reportes/comisiones?desde=&hasta=&sucursalId=` | `ADMIN_SUCURSAL`, `ADMIN_TENANT` | por empleado: nombre, servicios, ventas, comisión; más una fila "sin asignar" (servicios y ventas) |

`ReservaResponse` suma `empleadoId` y `empleadoNombre`. `EmpleadoResponse` suma `comisionPorcentaje`. El reporte usa el mismo rango de días de Bogotá que los otros reportes (`RangoReporte`) y solo reservas `COMPLETADA`.

## Datos
- `V32` (identity-access): `usuario.comision_porcentaje numeric(5,2) not null default 0` con `check (0..100)`, y `unique (id, tenant_id)` para la FK compuesta.
- `V33` (scheduling): `reserva.empleado_id uuid` con FK compuesta `(empleado_id, tenant_id) → usuario (id, tenant_id)` (misma defensa que V31), `reserva.comision_porcentaje numeric(5,2)`, índice `(empleado_id, fecha_hora_inicio)`.
- Sin tablas nuevas: RLS y grants no cambian. Pasa por el checklist de `rls-guardian`.
- `scheduling` no depende de `identity-access`: lee nombre, sucursal y porcentaje del empleado con SQL sobre `usuario` (patrón de `ContactoClienteRepositoryAdapter`, RLS aplica igual).

## Apps
- **App del cliente** (`mobile_app`): paso "{Empleado}" en Reservar, después de la sucursal: "Cualquiera" + uno por empleado (avatar con iniciales y nombre). Los horarios salen de `horarios-libres` (con el empleado si eligió uno). Confirmación y Mis reservas muestran "con {nombre}". Si la sucursal no tiene empleados, el paso no aparece.
- **Panel** (`admin_web`): la agenda muestra el empleado de cada reserva y permite reasignar; Empleados muestra y edita el porcentaje; Reportes suma "Comisiones" con la tabla por empleado del rango elegido.
- **Demo**: los 3 barberos con 50 %, 45 % y 40 %; el historial completado con empleado asignado y porcentaje congelado (los dos demos). Determinista por semilla.
- `Terminos` suma el singular `empleado` ("lavador" / "barbero").

## No metas
- Horario o turnos por empleado, días libres, liquidación/pago de comisiones, porcentaje por servicio.
- Comisiones en la app del empleado (va después si Marlon lo pide).

## Cómo se verifica
- Pruebas de dominio (`Reserva`): asignar en cada estado, congelar porcentaje al completar, auto-asignación al iniciar, cálculo y redondeo de la comisión.
- Pruebas de integración: crear con empleado ocupado → 400; empleado de otra sucursal u otro tenant → 404; cliente no puede reasignar → 403; `profesionales` no expone correo; reporte suma bien con promoción y excluye canceladas; `RlsPoliticasIntegrationTest` en verde.
- `./gradlew build` en verde (ArchUnit incluido); `flutter analyze` 0 y `flutter test` en verde en las tres librerías.
- A ojo en el navegador, 1920 y 390 px: reservar eligiendo barbero en la app y verlo en la agenda y en Comisiones del panel.
