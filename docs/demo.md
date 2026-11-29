# Demo público: datos que se mueven con la fecha

El demo (`admin_web` en GitHub Pages + backend en Render, ver `render.yaml`) usa el tenant
`demo` (login `demo@lavadero.app`). Sus datos NO viven en una migración ni en un script: los
genera el backend al arrancar y luego cada 30 minutos, relativos a la fecha y hora actuales en
America/Bogota.

## Qué genera

- Historial de 8 semanas con reservas `COMPLETADA`, solo en el pasado (~400 visitas), y algunas
  `CANCELADA`.
- Agenda de hoy anclada a la hora actual: `COMPLETADA` ya terminadas, 1-2 `EN_PROGRESO` sobre la
  hora actual y `PENDIENTE` después. Antes de abrir todo queda pendiente; después de cerrar, todo
  completado. Checklist de las que ya empezaron.
- `PENDIENTE` en los próximos 5 días.
- 107 clientes con perfiles para el CRM: frecuentes, ocasionales, nuevos, en riesgo y sin visitas.
  Nombres y placas inventados, correos `@example.com`, **sin teléfonos** (para que ningún botón de
  WhatsApp escriba a un número real).
- Catálogo de servicios, un cupón (`BIENVENIDO10`), incidencias, insumos con su kardex (stock nunca
  negativo; el aromatizante queda por debajo del mínimo) y gastos coherentes con los ingresos
  (arriendo, nómina, servicios, compras de insumos que coinciden con las entradas del kardex).

El generador (`GeneradorDatosDemo`) es puro y determinista (semilla = día): regenerar el mismo día
conserva el historial y solo mueve la agenda de hoy.

## Cuándo se regenera

`RefrescoDatosDemo` corre al arrancar y cada `lavadero.demo.revision` (30 min). Regenera solo el
tenant `demo` si los datos nunca se generaron, son de otro día (Bogotá) o tienen más de
`lavadero.demo.max-edad-horas` (6 h). La marca de generación es `insumo.creado_en`. Todo ocurre en
una transacción con `app.current_tenant_id` fijado (RLS) y un bloqueo asesor. Se borran y reescriben
servicios, clientes (usuarios con solo rol `CLIENTE`), vehículos, reservas, checklist, incidencias,
promociones, insumos, kardex y gastos del tenant demo; el admin y los empleados no se tocan. Si el
tenant, su sucursal, el admin o un empleado no existen (base vacía), se crean.

Una falla del refresco se registra en el log y nunca tumba el servicio.

## Seguridad: no puede correr fuera del demo

Dos seguros independientes: los componentes llevan `@Profile("demo")` y el refresco además exige
`lavadero.demo.refresco-habilitado=true` (lo fija `application-demo.yml`). `ProteccionPerfilDemoTest`
falla si algún componente del paquete `com.lavadero.bootstrap.demo` pierde el perfil, y comprueba
con un contexto Spring real que sin el perfil no se crea ningún bean.

## Variables

| Variable | Para qué |
|---|---|
| `SPRING_PROFILES_ACTIVE=demo` | Activa todo lo anterior (ya está en `render.yaml`). |
| `LAVADERO_DEMO_ADMIN_PASSWORD` | Opcional. Solo se usa si hay que crear el admin (base vacía); por defecto la clave pública del login de demo. |

## Regenerar los datos en Render

1. Fusionar a `main`: Render redespliega solo (autodeploy) y, al arrancar, regenera los datos.
2. Verificar en Render que `SPRING_PROFILES_ACTIVE=demo` aparece en Environment. Si el servicio no
   se sincroniza con el blueprint, agregarla a mano (Environment > Add; guarda y redespliega).
3. Forzar una regeneración sin cambios de código: Render > servicio > Manual Deploy > Restart
   service. Si los datos ya eran de hoy y de hace menos de 6 h, el arranque no regenera; en ese
   caso esperar a la siguiente revisión (<= 30 min) o a que cumplan 6 h.
4. Comprobar en el log la línea `Datos del demo regenerados para el tenant 'demo'` y entrar al demo.
