# Evaluación del asistente — s2-grafo-confirmaciones

- Fecha: 2026-12-06
- Modo: grafo
- Acierto total: 87.5 % (7/8)
- Latencia p50: 1243 ms
- Latencia p95: 2273 ms
- Tokens de entrada: 8174
- Tokens de salida: 2044
- Costo USD: 0.004149
- Motor de reglas: 0.0 %

## Acierto por categoría

| categoría | Acierto |
|---|---|
| confirmar_si | 100.0 % (2/2) |
| confirmar_no | 100.0 % (1/1) |
| confirmar_otra | 100.0 % (1/1) |
| no_cancelar | 100.0 % (1/1) |
| fuera_de_rango | 100.0 % (1/1) |
| confirmar_pide | 0.0 % (0/1) |
| reinicio | 100.0 % (1/1) |

## Acierto por negocio

| negocio | Acierto |
|---|---|
| lavadero | 100.0 % (7/7) |
| barberia | 0.0 % (0/1) |

## Fallos

- `C07`: efecto esperado: confirmar_cancelar; obtenido: mis_reservas
