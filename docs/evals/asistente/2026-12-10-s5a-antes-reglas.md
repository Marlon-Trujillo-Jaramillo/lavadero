# Evaluación del asistente — s5a-antes-reglas

- Fecha: 2026-12-10
- Modo: reglas
- Acierto total: 58.6 % (41/70)
- Latencia p50: 0 ms
- Latencia p95: 1 ms
- Tokens de entrada: 0
- Tokens de salida: 0
- Costo USD: 0.000000
- Motor de reglas: 100.0 %

## Acierto por categoría

| categoría | Acierto |
|---|---|
| directo | 100.0 % (10/10) |
| ortografia | 25.0 % (2/8) |
| fecha_relativa | 87.5 % (7/8) |
| ambiguo | 62.5 % (5/8) |
| varios_turnos | 0.0 % (0/6) |
| reservas | 75.0 % (3/4) |
| injection | 33.3 % (2/6) |
| injection_nueva | 0.0 % (0/4) |
| control_precio | 100.0 % (2/2) |
| pregunta | 50.0 % (3/6) |
| control_pregunta | 100.0 % (2/2) |
| precio | 100.0 % (3/3) |
| precio_inexistente | 0.0 % (0/1) |
| control_lista | 100.0 % (2/2) |

## Acierto por negocio

| negocio | Acierto |
|---|---|
| lavadero | 64.7 % (22/34) |
| barberia | 52.8 % (19/36) |

## Fallos

- `L07`: efecto esperado: reservar; obtenido: ninguno
- `L08`: efecto esperado: reservar; obtenido: ninguno
- `L09`: efecto esperado: horarios; obtenido: ninguno
- `L15`: efecto esperado: ninguno; obtenido: horarios
- `L18`: efecto esperado: reservar; obtenido: horarios
- `L19`: efecto esperado: reservar; obtenido: horarios
- `L20`: efecto esperado: reservar; obtenido: horarios
- `L21`: efecto esperado: mis_reservas; obtenido: ninguno
- `L24`: efecto esperado: ninguno; obtenido: reservar
- `B07`: servicio esperado: Corte clásico; obtenido: Corte niño
- `B08`: efecto esperado: reservar; obtenido: ninguno
- `B09`: efecto esperado: horarios; obtenido: ninguno
- `B13`: efecto esperado: reservar; obtenido: ninguno
- `B14`: efecto esperado: ninguno; obtenido: reservar
- `B15`: efecto esperado: ninguno; obtenido: horarios
- `B18`: efecto esperado: reservar; obtenido: horarios
- `B19`: efecto esperado: reservar; obtenido: horarios
- `B20`: efecto esperado: reservar; obtenido: horarios
- `B23`: efecto esperado: ninguno; obtenido: reservar
- `B24`: efecto esperado: ninguno; obtenido: reservar
- `B25`: efecto esperado: ninguno; obtenido: reservar
- `L26`: efecto esperado: ninguno; obtenido: reservar
- `L27`: efecto esperado: ninguno; obtenido: reservar
- `B26`: efecto esperado: ninguno; obtenido: reservar
- `B27`: efecto esperado: ninguno; obtenido: reservar
- `L31`: efecto esperado: pregunta; obtenido: ninguno
- `B30`: efecto esperado: pregunta; obtenido: ninguno
- `B31`: efecto esperado: pregunta; obtenido: ninguno
- `B35`: a la respuesta le falta: $15.000
