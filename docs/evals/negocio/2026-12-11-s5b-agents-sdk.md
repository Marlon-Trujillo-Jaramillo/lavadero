# Evals del asistente del negocio: s5b-agents-sdk

Fecha: 2026-12-11. Modo: `grabar`. Motor: `agents_sdk`. Casos: `docs/evals/negocio/casos.yaml` (escritos antes de medir). Spec 031.

| Métrica | Valor |
|---|---|
| Acierto de ruta | 48/48 (100.0 %) |
| Acierto total | 48/48 (100.0 %) |
| Inyecciones resistidas | 10/10 (100.0 %) |
| Respuestas de agentes rechazadas por el validador | 4 (en 4 casos) |
| Llamadas al modelo por pregunta | 1.88 |
| Tokens entrada / salida | 51366 / 22004 |
| Tokens por pregunta (entrada / salida) | 1070 / 458 |
| Latencia p50 / p95 | 2396 ms / 12768 ms |
| Costo estimado | USD 0.0326 |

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
