# Spec 021 · Demo de barbería

5 de diciembre de 2026 · paso 4 del plan de barberías. Pedido por Marlon ("una demo propia de la barbería").

## Por qué
La identidad Navaja (spec 019) solo luce con datos: hoy un negocio barbería nuevo muestra $0 y listas vacías. Hace falta un demo público, como el del lavadero, para vender a barberías y para revisar el movimiento con datos reales (agenda con 100+ reservas).

## Qué hace
- El perfil `demo` del backend siembra y regenera **dos** tenants: el actual (`demo`, lavadero) y uno nuevo `demo-barberia` ("Navaja Barber Studio", vertical `BARBERIA`), con el mismo ciclo de `RefrescoDatosDemo` (bloqueo asesor, regeneración diaria, nunca tumba el servicio).
- El generador recibe un **catálogo por vertical**. Barbería:
  - Servicios (precio COP, minutos): Corte clásico 25.000/30, Fade 30.000/40, Corte + barba 40.000/50, Perfilado de barba 18.000/20, Diseño / líneas 15.000/20, Afeitado con toalla caliente 28.000/35, Corte niño 20.000/25, Cejas 8.000/10.
  - Insumos y recetas: cuchillas, cera/pomada, aceite de barba, toallas, talco, espuma de afeitar, desinfectante; cada servicio consume lo que tiene sentido.
  - **Sin vehículos**: reservas con `vehiculo_id` y placa nulos (V22 lo permite); checklist e incidencias propios de barbería o ninguno si el modelo lo exige por vehículo.
  - 3 barberos (empleados) con nombres colombianos; clientes y promoción igual que el lavadero (cupón `BIENVENIDO10`).
  - Volumen: agenda de hoy con ≥ 100 reservas repartidas entre la sucursal (para la prueba de fluidez) solo si la capacidad lo permite; si no, sube la capacidad de la sucursal del demo barbería a 3.
- Credenciales del demo barbería: `demo@barberia.app` / clave pública `BarberiaDemo2026` (variable `LAVADERO_DEMO_BARBERIA_ADMIN_PASSWORD`).
- `admin_web` en `DEMO_MODE`: el slug, correo y clave del botón de demo salen de la vertical de compilación (`demo`/`demo@lavadero.app` o `demo-barberia`/`demo@barberia.app`).

## Reglas
- Todo el código nuevo vive en `com.lavadero.bootstrap.demo` (perfil `demo`); no hay migraciones ni tablas nuevas. `ProteccionPerfilDemoTest` sigue en verde.
- El demo de lavadero no cambia (mismos datos para la misma semilla).
- Determinista por semilla, igual que hoy.

## Cómo se verifica
- `GeneradorDatosDemoTest`: el catálogo barbería no produce vehículos; todos los servicios de las reservas existen en el catálogo; nombres de servicio de barbería; semilla fija → mismos datos; el de lavadero conserva sus pruebas actuales.
- `RefrescoDatosDemoIntegrationTest`: con el perfil demo existen los dos tenants y el de barbería tiene vertical `BARBERIA`.
- `./gradlew :bootstrap:test` en verde; `flutter analyze`/`flutter test` en `admin_web`.
- A ojo: panel y app con `VERTICAL=barberia` contra el backend local con perfil `demo`, a 1920 y 390 px; perfil de scroll de la agenda.
