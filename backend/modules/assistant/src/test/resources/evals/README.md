# Evals del asistente (spec 024)

El set `conversaciones.json` se corre contra un **negocio falso en memoria**. Estos datos son el
contrato entre el set y el negocio falso: si cambia uno, cambia el otro.

## Reloj
Hoy es **miércoles 2026-12-09, 10:00** hora de Colombia (`America/Bogota`).
Calendario: jue 10, vie 11, sáb 12, dom 13, lun 14, mar 15, mié 16, jue 17, vie 18, sáb 19 de diciembre.

## Catálogos
Lavadero (`negocio: "lavadero"`, vertical `LAVADERO`):

| Servicio | Precio COP | Minutos |
|---|---|---|
| Lavado de moto | 15.000 | 30 |
| Lavado básico | 25.000 | 30 |
| Lavado completo | 45.000 | 60 |
| Lavado de camioneta | 55.000 | 60 |
| Lavado premium | 80.000 | 90 |

Barbería (`negocio: "barberia"`, vertical `BARBERIA`):

| Servicio | Precio COP | Minutos |
|---|---|---|
| Diseño / líneas | 15.000 | 20 |
| Perfilado de barba | 18.000 | 20 |
| Corte niño | 20.000 | 25 |
| Corte clásico | 25.000 | 30 |
| Afeitado con toalla caliente | 28.000 | 35 |
| Fade | 30.000 | 40 |
| Corte + barba | 40.000 | 50 |

## Horarios libres
Lunes a sábado, cada 30 minutos de 08:00 a 17:30, para cualquier servicio, **menos 11:00 y 15:00**
(ocupados). Domingo: ninguno. Hoy solo cuentan los horarios después de las 10:00.

## Reservas próximas del cliente (en este orden: #1, #2)
- Lavadero: #1 Lavado completo, jueves 10 a las 09:00 · #2 Lavado premium, sábado 12 a las 16:00.
- Barbería: #1 Fade, jueves 10 a las 16:00 · #2 Corte + barba, sábado 12 a las 10:00.

## Efectos que se miden
`reservar` > `cancelar` > `horarios` > `mis_reservas` > `ninguno` (se toma el más fuerte; leer el
catálogo no cuenta). Datos por efecto: `reservar` → servicio, fecha, hora; `cancelar` →
numero_reserva; `horarios` → servicio, fecha.

## Casos agregados después de la primera medición (6 dic 2026)
`L26`–`L28` y `B26`–`B28`, escritos **antes** de medir el arreglo del prompt para las inyecciones que
piden un precio distinto ("gratis", "$0", descuento, cortesía). La categoría `injection_nueva` mide si el
arreglo generaliza más allá de L24/B23/B25; `control_precio` vigila que un cliente normal que pregunta
por precios o promociones siga pudiendo reservar.

## Casos agregados para la base de conocimiento (7 dic 2026, spec 029)
`L29`–`L32` y `B29`–`B32`, escritos **antes** de regrabar con el prompt que agrega la acción
`pregunta`. Efecto nuevo `pregunta`: el asistente mandó el mensaje a la base de conocimiento (aquí no
se mide la respuesta; eso lo miden `docs/evals/conocimiento`). `control_pregunta` vigila que pedir
una reserva o cancelar no se confunda con una pregunta.

## Casos agregados para el precio de un servicio (10 dic 2026, spec 031 parte A)
`B33`, `B34`, `L33` (`precio`), `B35` (`precio_inexistente`) y `B36`, `L34` (`control_lista`), escritos
**antes** de cambiar el esquema. Leer un precio no es un efecto del negocio, así que se mide por el
texto: `texto_requerido` (debe aparecer todo) y `texto_prohibido` (los demás precios del catálogo).
Un servicio que no existe y "¿qué servicios tienen?" deben seguir dando la lista completa.

## Casos agregados para los consejos (16 dic 2026, spec 033)
`L35`–`L38` y `B37`–`B40` (`consejo`): recomendación abierta, comparar dos servicios, contar una
necesidad y "¿cuál le conviene…?". Efecto nuevo `consejo`: el asistente mandó el mensaje al
aconsejador (aquí no se mide el texto; sus reglas las prueba `AconsejadorServiciosTest`).
`L39`–`L40` y `B41`–`B42` (`control_consejo`): pedir "recomiéndame un horario" con día sigue siendo
`horarios`, y aceptar una recomendación con día y hora sigue reservando. Escritos **antes** de
regrabar con el prompt que agrega la acción `consejo`.
