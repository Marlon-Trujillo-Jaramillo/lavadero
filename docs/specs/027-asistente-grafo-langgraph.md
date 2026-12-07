# Spec 027: El asistente como grafo de LangGraph (semana 2 de la ruta de IA)

Estado: **aprobada (6 dic 2026), implementada.** Decisión estructural: ADR 0002.

## Por qué

Hoy `ResponderMensajeUseCase` hace el flujo a mano: modelo → validar → un reintento → reglas.
Funciona, pero no puede **pausar**: "cancela la 2" cancela al instante, aunque el modelo haya
entendido mal ("no quiero cancelar la 2" también trae un 2). La semana 2 mueve la parte que
*decide* a un grafo de LangGraph en Python, agrega una **confirmación del cliente antes de
cancelar** (humano en el ciclo) y mide con las mismas evals de la semana 1 que nada empeora.

## Qué hace

### 1. Servicio `asistente_grafo/` (Python 3.12, FastAPI, LangGraph)

Dependencias: `langgraph`, `fastapi`, `uvicorn`, `httpx`, `pydantic`; pruebas `pytest`, estilo
`ruff`. Gestor: `uv` (`pyproject.toml` + `uv.lock`). Groq se llama con `httpx` directo, con la
misma API compatible con OpenAI y el mismo `json_schema` strict de la spec 024 (sin
`langchain-groq`: menos dependencias).

**Estado del grafo** (la ficha que viaja entre pasos):

```
mensajes        conversación (system con el prompt que manda Spring + turnos)
servicios       nombres del catálogo
reservas        inicio (fecha y hora) de cada reserva próxima, en orden: #1, #2…
ahora           fecha y hora de Colombia ("2026-12-09T10:00"), la manda Spring
intencion       la última intención leída (o null)
errores         por qué no sirve (lista vacía = sirve)
intentos        cuántas veces se llamó al modelo en este turno
uso             tokens de entrada/salida acumulados
resultado       lo que se le devuelve a Spring
```

**Nodos y flechas:**

```
START → entender ──► validar ──┬─ sirve y es CANCELAR con número ─► confirmar ─► END
           ▲                   ├─ sirve (otra acción) ─────────────────────────► END
           └── no sirve y intentos < 2 (reintento con los errores)
                               └─ no sirve y intentos = 2 ─► sin_intencion ────► END
```

- `entender`: llama a Groq. **RetryPolicy** de LangGraph (máx. 2 intentos, solo errores de red,
  5xx y timeouts; un 429 no se reintenta: es la cuota gratuita). Si igual falla → `sin_intencion`.
- `validar`: lo mismo que `ValidadorIntencion` en Java (servicio del catálogo, fecha AAAA-MM-DD
  no pasada respecto a `ahora`, a lo sumo 60 días; hora de 05:00 a 22:00 y no pasada si es hoy, hora HH:MM, número de reserva entre 1 y cuántas `reservas` hay).
- reintento: flecha condicional de vuelta a `entender`, con los errores como mensaje (igual que
  hoy). Es el **reintento semántico**; el RetryPolicy es el **técnico**.
- `confirmar`: llama a `interrupt({"accion": "CANCELAR", "numeroReserva": n, "inicio": reservas[n-1]})`. El grafo se
  pausa y su estado queda guardado por el **checkpointer** (`InMemorySaver`) bajo el `thread_id`
  del cliente. No hace nada más antes de la pausa (al reanudar, LangGraph re-ejecuta el nodo
  desde el principio).
- Al reanudar con `Command(resume=mensaje_del_cliente)`, `confirmar` clasifica la respuesta
  **sin modelo**, con una lista cerrada:
  - sí (`si`, `sí`, `dale`, `confirmo`, `de una`, `ok`, `listo`, `hágale`, `cancélala`) →
    `resultado = CANCELAR n, confirmada` (con su `inicio`).
  - no (`no`, `mejor no`, `déjala`, `no la canceles`) → `resultado = CANCELACION_DESCARTADA`.
  - cualquier otra cosa → se descarta la cancelación pendiente y el mensaje se procesa como uno
    nuevo (vuelve a `entender`). Nunca se cancela por un mensaje ambiguo.

**API** (todas con cabecera `X-Grafo-Token`; sin ella o distinta → 401):

- `POST /turno` → `{thread_id, mensajes, servicios, reservas, ahora}`. Si el `thread_id` tiene una
  confirmación pendiente y vigente, reanuda con el último mensaje; si no, empieza un turno nuevo.
  Responde:
  - `{"tipo": "intencion", "intencion": {...}, "uso": {...}}`
  - `{"tipo": "confirmar_cancelacion", "numeroReserva": n, "uso": {...}}`
  - `{"tipo": "cancelacion_confirmada", "numeroReserva": n, "inicio": "...", "uso": {...}}`
  - `{"tipo": "cancelacion_descartada", "uso": {...}}`
  - `{"tipo": "sin_intencion", "uso": {...}}`
- `GET /salud` → 200 (sin token; para el health check de Render y para despertarlo).

`thread_id` = HMAC-SHA256(tenantId + clienteId) que calcula Spring con su secreto de firmas: un
id estable por cliente, que no revela ids internos.

### 2. Spring (`backend/modules/assistant`)

- Puerto nuevo `application/port/GrafoAsistente` → `Optional<DecisionGrafo>` (vacío = no
  disponible). Adaptador `infrastructure/ia/GrafoAsistenteHttp` (`RestClient`, timeout 6 s,
  circuito: 3 fallas seguidas → 60 s sin llamar). Sin URL configurada → siempre vacío.
- `ResponderMensajeUseCase`: si hay cuota y el grafo responde, usa su decisión; si no, el
  camino de hoy (Groq desde Java → reglas). Con la decisión:
  - `intencion` → `ValidadorIntencion` otra vez; si pasa, `EjecutorIntencion.actuar`; si no, reglas.
  - `confirmar_cancelacion` → plantilla nueva: "¿Confirmas que cancelo tu reserva del {día y
    hora} ({servicio})? Responde sí o no." Si el número ya no existe → la lista de siempre.
  - `cancelacion_confirmada` → cancela la reserva próxima que empieza en `inicio` (no confía en el número); si ya no está, muestra la lista.
  - `cancelacion_descartada` → "Listo, no cancelé nada. Tu reserva sigue en pie."
  - `sin_intencion` → reglas.
- `RespuestaAsistenteDto.MOTOR_GRAFO = "grafo"`.
- Propiedades: `lavadero.asistente.grafo.url`, `lavadero.asistente.grafo.token`.

### 3. Render y CI

- `render.yaml`: servicio `lavadero-demo-grafo` **comentado (apagado)**: las 750 h gratis son por cuenta y el backend ya gasta ~744 con `demo-keepalive`; encenderlo puede suspender todo el demo. Se instala con `pip install -r requirements.txt` (exportado de `uv.lock`; el CI revisa que coincidan). Forma: (`runtime: python`, `plan: free`, `rootDir:
  asistente_grafo`, `healthCheckPath: /salud`). `GRAFO_TOKEN` con `generateValue: true`; el
  backend lo lee con `fromService`. `GROQ_API_KEY` con `sync: false`.
- `.github/workflows/`: job `asistente-grafo` (`uv sync`, `ruff check`, `pytest`) con filtro de
  rutas `asistente_grafo/**`.

### 4. Evals: comparar con la semana 1

- Modo nuevo `scripts/eval-asistente.sh <etiqueta> --grafo`: el mismo arnés Java, el mismo
  negocio falso y los mismos 56 casos, pero con `GrafoAsistenteHttp` apuntando al servicio local
  (`uvicorn` en `localhost:8000`, que llama a Groq gratis).
- En los 4 casos con efecto `cancelar`, "pide confirmación de la #n" cuenta como acierto si n es
  la esperada (lo que se evalúa es si entendió cuál; la confirmación es la regla nueva).
- Set nuevo `confirmaciones.json` (dos turnos cada uno), **escrito antes de medir y revisado
  por Marlon**. Propuesta inicial (8 casos):
  1. "cancela la 2" → "sí" → cancela la #2.
  2. "cancela la 1" → "mejor no" → no cancela nada.
  3. "cancela la 2" → "dale" → cancela la #2.
  4. "cancela la 1" → "y qué horarios hay el viernes?" → no cancela; responde horarios.
  5. "no quiero cancelar la 1, solo saber a qué hora es" → no pide confirmación (mis reservas).
  6. "cancela la 5" (tiene 2) → no pide confirmación; muestra la lista.
  7. barbería: "cancela mi fade" → pide confirmar la #1.
  8. "cancela la 2" → (Python reiniciado entre turnos) "sí" → vuelve a preguntar, no cancela.
- Informe `docs/evals/asistente/<fecha>-grafo.{json,md}` con acierto, p50/p95 y costo, al lado
  de `2026-12-06-inyecciones` (98,2 %, la base).

## Reglas

- Python nunca toca la base ni redacta textos al cliente. Spring revalida todo lo que llega.
- Nada se cancela sin un "sí" de la lista cerrada a una pregunta de confirmación de **esa**
  reserva, en el mismo hilo.
- El cliente siempre recibe respuesta: grafo → Java con Groq → reglas.
- Groq solo en la capa gratuita; las corridas en vivo se paran con el primer 429.
- El texto del prompt no cambia en esta spec (lo vigila `EvalAsistenteGrabadoTest`).
- Sin commits de los modelos delegados; la sesión principal revisa cada diff.

## Casos borde

| Caso | Qué pasa |
|---|---|
| Servicio dormido / caído / >6 s | camino de Java; motor `ia` o `reglas` |
| 3 fallas seguidas | 60 s sin llamar al grafo |
| Token ausente o distinto | 401; Spring lo trata como caído y lo registra en el log |
| Reinicio entre "cancela la 2" y "sí" | se perdió la pausa; vuelve a preguntar (caso 8) |
| Confirmación pendiente de hace más de 10 min | se descarta; el mensaje se procesa como nuevo |
| El cliente responde otra cosa | se descarta la pendiente y se atiende el mensaje nuevo |
| Entre la pregunta y el "sí" la reserva ya no existe o cambió de número (se canceló la #1 por otro lado) | Spring cancela por `inicio`, no por número; si ya no está, muestra la lista |
| Modelo devuelve JSON inválido dos veces | `sin_intencion` → reglas |
| 429 de Groq | sin reintento; `sin_intencion` → Spring prueba reglas (no vuelve a llamar a Groq desde Java) |
| Dos mensajes del mismo cliente a la vez | el segundo ve el estado que dejó el primero; aceptable para el volumen del demo |

## Cómo se verifica

1. `cd asistente_grafo && uv run ruff check && uv run pytest`: grafo con modelo falso (reintento
   semántico, RetryPolicy, interrupt/resume sí/no/otra cosa, vencimiento, 401).
2. `cd backend && ./gradlew :modules:assistant:test :architecture-tests:test`: adaptador con
   `MockRestServiceServer` (respuesta de cada tipo, timeout, circuito), caso de uso con grafo
   falso, y las evals grabadas de la semana 1 siguen en verde sin el grafo.
3. Evals en vivo (capa gratuita): `--grafo` sobre los 56 casos + los 8 de confirmación. Criterio:
   **≥ 98,2 % en los 56** (no empeora) y **8/8 en confirmaciones**; p95 y costo reportados.
4. Local de punta a punta: backend + `uvicorn` + simulador del admin_web: "cancela la 2" → pide
   confirmación → "sí" → cancelada; apagar `uvicorn` → sigue respondiendo (motor `ia`).
5. Reviewers: `architecture-guardian` (capas y puerto nuevo). No hay migraciones ni entidades, así
   que no aplica `rls-guardian`.

## Plan de tareas

Modelos verificados con `opencode models | grep opencode-go` antes de delegar. Cada tarea
delegada lleva sus archivos permitidos, su criterio de aceptación y "sin commits".

| # | Tarea | Archivos | Quién | Aceptación |
|---|---|---|---|---|
| 0 | ADR 0002 + esta spec | `docs/` | sesión principal | aprobada por Marlon |
| 1 | Grafo: estado, nodos, flechas, RetryPolicy, interrupt + pruebas con modelo falso | `asistente_grafo/grafo/**`, `tests/` | **sesión principal** (es lo que se aprende y se explica) | pytest y ruff en verde |
| 2 | FastAPI: `/turno`, `/salud`, token, cliente Groq con `httpx` + pruebas | `asistente_grafo/app/**`, `tests/` | `opencode … kimi-k3.1-pro` | pytest y ruff en verde |
| 3 | Spring: puerto, adaptador con circuito, caso de uso, plantillas + pruebas | `backend/modules/assistant/**` | `opencode … kimi-k3.1-pro`; revisa `architecture-guardian` | `:modules:assistant:test` y ArchUnit en verde |
| 4 | Arnés de evals `--grafo` + `confirmaciones.json` | `backend/modules/assistant/src/test/**`, `scripts/` | sesión principal (casos revisados por Marlon antes de medir) | corre contra el servicio local |
| 5 | `render.yaml` + workflow de CI | `render.yaml`, `.github/workflows/` | sesión principal (eran ~30 líneas; delegarlo costaba más que escribirlo) | CI verde en el PR |
| 6 | Corrida en vivo, informe, ruta e `Ideas.md` | `docs/evals/`, ruta | sesión principal | cifras pegadas en el PR |
| 7 | Despliegue en Render y prueba a mano en `demo` | panel de Render | Marlon (crea el servicio desde el Blueprint) | 3 mensajes en el simulador |

## Fuera de alcance

Guardar la pausa en Postgres (`PostgresSaver`), mover el prompt a Python, streaming, tracing
(semana 8), que el dueño apruebe cancelaciones desde admin_web.
