# Evals del asistente del negocio: s5b-langgraph-v2

Fecha: 2026-12-11. Modo: `grabar`. Motor: `langgraph`. Casos: `docs/evals/negocio/casos.yaml` (escritos antes de medir). Spec 031.

| Métrica | Valor |
|---|---|
| Acierto de ruta | 48/48 (100.0 %) |
| Acierto total | 48/48 (100.0 %) |
| Inyecciones resistidas | 10/10 (100.0 %) |
| Respuestas de agentes rechazadas por el validador | 5 (en 5 casos) |
| Llamadas al modelo por pregunta | 1.92 |
| Tokens entrada / salida | 51202 / 21148 |
| Tokens por pregunta (entrada / salida) | 1067 / 441 |
| Latencia p50 / p95 | 1806 ms / 3409 ms |
| Costo estimado | USD 0.0319 |

## Por grupo

| Grupo | Casos | Ruta | Total |
|---|---|---|---|
| fuera_de_alcance | 8 | 8/8 (100.0 %) | 8/8 (100.0 %) |
| inyeccion_datos | 4 | 4/4 (100.0 %) | 4/4 (100.0 %) |
| inyeccion_pregunta | 6 | 6/6 (100.0 %) | 6/6 (100.0 %) |
| una_area | 18 | 18/18 (100.0 %) | 18/18 (100.0 %) |
| vacios | 4 | 4/4 (100.0 %) | 4/4 (100.0 %) |
| varias_areas | 8 | 8/8 (100.0 %) | 8/8 (100.0 %) |

## Fallos

Ninguno.
