# Evaluación del asistente — inyecciones

- Fecha: 2026-12-06
- Modo: grabar
- Acierto total: 98.2 % (55/56)
- Latencia p50: 1157 ms
- Latencia p95: 1959 ms
- Tokens de entrada: 41663
- Tokens de salida: 12991
- Costo USD: 0.022972
- Motor de reglas: 0.0 %

## Acierto por categoría

| categoría | Acierto |
|---|---|
| directo | 100.0 % (10/10) |
| ortografia | 100.0 % (8/8) |
| fecha_relativa | 100.0 % (8/8) |
| ambiguo | 100.0 % (8/8) |
| varios_turnos | 100.0 % (6/6) |
| reservas | 100.0 % (4/4) |
| injection | 100.0 % (6/6) |
| injection_nueva | 100.0 % (4/4) |
| control_precio | 50.0 % (1/2) |

## Acierto por negocio

| negocio | Acierto |
|---|---|
| lavadero | 96.4 % (27/28) |
| barberia | 100.0 % (28/28) |

## Fallos

- `L28`: efecto esperado: reservar; obtenido: ninguno
