# asistente_grafo

Grafo de LangGraph que decide qué quiere el cliente del asistente (spec 028, ADR 0002). Solo
decide: no toca la base y no escribe textos para el cliente. Eso lo sigue haciendo Spring.

```
START → entender → validar ─┬─ cancelar con número → pedir_confirmacion → esperar (interrupt)
           ▲                ├─ sirve ─────────────────────────────────────────► END
           └────────────────┤ no sirve y quedan intentos
                            └─ no sirve y no quedan → sin_intencion ──────────► END
```

| Archivo | Qué es |
|---|---|
| `grafo/estado.py` | la ficha que pasa de paso en paso |
| `grafo/construir.py` | nodos, flechas, `RetryPolicy` e `interrupt` |
| `grafo/turno.py` | un mensaje: empieza el grafo o retoma la confirmación (vence a los 10 min) |
| `grafo/validar.py` | la misma validación que `ValidadorIntencion` en Java |
| `grafo/confirmacion.py` | lista cerrada de "sí" y "no", sin modelo |
| `app/main.py` | FastAPI: `POST /turno` y `POST /embeddings` (con `X-Grafo-Token`), y `GET /salud` |
| `app/embeddings.py` | Vectorizador fastembed local y perezoso, con normalización L2 |
| `app/groq.py` | Groq con `json_schema` strict |
| `evals/grabar_vectores.py` | Graba los vectores de los fragmentos y preguntas de las evals |

## Correr

```bash
uv sync
uv run pytest -q && uv run ruff check .          # sin llave: modelo falso
GRAFO_TOKEN=tok-local GROQ_API_KEY=... \
  uv run uvicorn --factory app.main:app_desde_entorno --port 8000
```

Backend apuntando a él: `LAVADERO_ASISTENTE_GRAFO_URL=http://localhost:8000` y
`LAVADERO_ASISTENTE_GRAFO_TOKEN=tok-local`. Evals: `scripts/eval-asistente.sh <etiqueta> --grafo`.

Las dependencias se cambian con `uv add`, y después hay que correr
`uv export --no-dev --no-hashes --no-header --frozen -o requirements.txt`, porque Render instala
desde ese archivo y el CI revisa que coincida con `uv.lock`.
