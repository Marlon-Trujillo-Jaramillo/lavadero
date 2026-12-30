# 034 — El demo deja dormir la base cuando nadie lo usa

## Problema

El demo se cayó el 2026-12-26 22:04 UTC: Neon agotó las 100 CU-horas gratis del mes (a 0,25 CU son
400 h de base despierta; un mes tiene ~744). La base estuvo despierta sin parar desde el
2026-12-10 20:27 UTC, cuando la cadena `demo-keepalive` (PR #73) empezó a mantener despierto el
backend todo el día. Neon suspende la base tras 5 min sin consultas, y el backend despierto nunca
los deja pasar:

| Quién consulta sin visitas | Cada cuánto |
|---|---|
| `/actuator/health` (keepalive y Render) | 9 min o menos |
| `RelayOutbox` | 1 s |
| `RefrescoDatosDemo` y `VectoresDemo` | 30 min |
| Hikari, al renovar 10 conexiones ociosas | ~30 min |

Quitar solo el chequeo del ping no alcanza: el relay por sí solo mantiene la base despierta.

## Qué hace

Solo cambia el perfil `demo`; en cualquier otro despliegue el relay y la salud siguen igual.

1. **Salud sin base**: `management.health.db.enabled=false`.
2. **Relay en reposo**: `ActividadReciente` guarda en memoria la hora de la última petición a
   `/api/**`. Con `lavadero.mensajeria.reposo-tras` (demo: 5 min; por defecto 0 = nunca reposa), el
   relay no consulta si nadie ha usado la API en ese tiempo.
3. **Refresco con memoria**: `RefrescoDatosDemo` recuerda la marca de cada demo y va a la base solo
   si los datos ya vencieron, si hubo visitas desde la última revisión o si la anterior falló.
   `VectoresDemo`, solo si hubo visitas o si falló.
4. **Pool sin conexiones ociosas**: `minimum-idle: 0`.

## Casos borde

- Arranque: cuenta como actividad, así sale lo que quedó pendiente en el outbox.
- Evento con reintento pendiente al entrar en reposo: espera a la siguiente visita. No se pierde.
- Visitante que cambia la clave pública: se restablece en la siguiente revisión, como antes.
- Primera visita tras el reposo: paga el despertar de la base, no el arranque del backend.
- Base caída: la salud del demo sigue `UP`. Es a propósito; reiniciar el backend no la arregla.

## Cómo se verifica

- `DemoDejaDormirLaBaseIntegrationTest`: la app real con perfil `demo` contra Postgres; con pings a
  la salud y sin visitas no llega ninguna consulta, y una petición a `/api/**` reactiva el relay.
- Pruebas unitarias de `ActividadReciente`, el filtro y la regla del refresco.
- En producción, desde el 2027-01-01 (reinicio de la cuota): en Neon deben volver a aparecer
  operaciones `suspend_compute`, y el consumo quedar muy por debajo de 100 CU-horas al mes.
