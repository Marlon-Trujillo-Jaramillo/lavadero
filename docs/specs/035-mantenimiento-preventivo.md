# Spec 035: Mantenimiento preventivo por vehículo

Estado: **implementada** (16 dic 2026), solo backend. La pantalla en `admin_web` queda para después.

## Qué hace

El dueño dice cada cuánto se repite un servicio ("cambio de aceite cada 5.000 km o cada 180
días, lo que llegue primero"). Al completar una reserva, el empleado puede anotar el kilometraje
del vehículo. Con eso, el backend arma un **semáforo** por vehículo y servicio:

| Estado | Cuándo |
|---|---|
| `VENCIDO` | Ya pasó el kilometraje o la fecha del siguiente servicio |
| `PROXIMO` | Faltan 15 días o menos (estimados), o el 10 % del intervalo en km o menos |
| `SIN_DATOS` | El plan es solo por km y el último servicio no tiene lectura: no se puede saber |
| `AL_DIA` | Lo demás |

Y una **fecha estimada**: con dos lecturas del odómetro se calcula cuántos km recorre el vehículo
al día. Un taxi que hace 300 km/día y está a 3.000 km del cambio de aceite tiene la fecha
estimada en 10 días, aunque por tiempo le falten meses.

## Por qué

Es el paso de "lavadero que agenda" a "gestión de flotas": una empresa con 40 vehículos no quiere
recordar a mano cuál toca. Los datos ya estaban (vehículo, reservas completadas); faltaban el
plan y el kilometraje.

## Diseño

- **Regla pura**: `CalculadoraMantenimiento` (dominio, sin Spring ni base). Toda la lógica del
  semáforo vive ahí y se prueba en milisegundos (`CalculadoraMantenimientoTest`, 8 casos).
- **El odómetro no retrocede**: `LecturaKilometraje.nueva` rechaza una lectura menor que la
  anterior (error de digitación). Así el ritmo de km por día nunca es negativo.
- **Una lectura mal digitada se corrige**: un cero de más ("500000") haría rechazar toda lectura
  posterior. El administrador corrige la de esa reserva; el valor nuevo debe caber entre la lectura
  anterior y la siguiente del vehículo.
- **Varias sucursales**: el último servicio se elige en todo el negocio y después se filtra. El
  vehículo aparece en la sucursal que lo atendió por última vez; la otra ya no lo ve vencido.
- **Completar con kilometraje** es un caso de uso nuevo que reutiliza `CompletarReservaUseCase`
  en la misma transacción: si la lectura es inválida, la reserva tampoco queda completada. El
  endpoint viejo de completar no cambia (las apps actuales siguen igual).
- **Sin N+1**: el semáforo hace 3 consultas sin importar cuántos vehículos haya (planes, última
  reserva completada por vehículo y servicio con `distinct on`, lecturas de esos vehículos).
- **Persistencia en SQL directo** (como el CRM): tablas pequeñas y un modelo de lectura que cruza
  reserva, vehículo, servicio y plan.

## Datos (`V36__mantenimiento_preventivo.sql`)

- `plan_mantenimiento (tenant_id, servicio_id)` con `intervalo_km` y/o `intervalo_dias`.
- `lectura_kilometraje` (vehículo, reserva opcional, km, fecha). Una lectura por reserva.
- Ambas con `tenant_id`, RLS `ENABLE + FORCE`, política con `nullif`, `GRANT` a `lavadero_app` e
  índices en sus FKs. Además cada consulta filtra por el tenant actual (defensa en profundidad,
  en lugar del filtro de Hibernate, que solo existe para entidades JPA).
- FKs con `(id, tenant_id)`: Postgres no aplica RLS al validar una FK.
- El refresco del demo (`EscritorDatosDemo`) borra estas dos tablas antes que reserva, vehículo y
  servicio.
- Índice parcial en `reserva (vehiculo_id, servicio_id, fecha_hora_inicio desc) where estado =
  'COMPLETADA'` para la consulta del semáforo.

## Endpoints

| Método | Ruta | Rol |
|---|---|---|
| `PUT` | `/api/v1/mantenimiento/planes/{servicioId}` `{intervaloKm, intervaloDias}` | ADMIN_TENANT |
| `GET` | `/api/v1/mantenimiento/planes` | ADMIN_SUCURSAL, ADMIN_TENANT |
| `GET` | `/api/v1/mantenimiento/vehiculos?sucursalId=` | ADMIN_SUCURSAL (solo su sucursal), ADMIN_TENANT |
| `PATCH` | `/api/v1/agenda/reservas/{id}/completar-con-kilometraje` `{kilometraje}` | EMPLEADO, ADMIN_SUCURSAL, ADMIN_TENANT |
| `PATCH` | `/api/v1/agenda/reservas/{id}/kilometraje` `{kilometraje}` (corrige) | ADMIN_SUCURSAL (solo su sucursal), ADMIN_TENANT |

## Cómo se verifica

- `CalculadoraMantenimientoTest`: al día, vencido por km, vencido por tiempo, próximo por ritmo
  (taxi), próximo por 10 %, sin kilometraje, validaciones del plan, odómetro que no retrocede.
- `MantenimientoIntegrationTest` (Postgres real, rol `lavadero_app`): un tenant no ve planes,
  lecturas ni historial de otro ni puede referenciar su vehículo o servicio; el plan se reemplaza
  sin duplicarse; último servicio entre sucursales; corrección del kilometraje.
- `RefrescoDatosDemoIntegrationTest`: el demo se regenera con planes y lecturas creados.
- `RlsPoliticasIntegrationTest` (ya existente) confirma que las tablas nuevas tienen RLS forzada.

## Fuera de alcance (siguientes pasos)

- Pantalla del semáforo en `admin_web` y campo de kilometraje al completar en `mobile_app`.
- Avisar al cliente por WhatsApp cuando su vehículo pasa a `PROXIMO` (reusar spec 015).
- Que el asistente responda "¿qué vehículos tienen mantenimiento vencido?" (spec 031).
- Lecturas que lleguen de GPS/telemetría en vez de digitadas.
