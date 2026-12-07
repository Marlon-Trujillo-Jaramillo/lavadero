# Spec 029: Base de conocimiento por negocio con RAG (pgvector + búsqueda híbrida)

Estado: **implementada** (7 dic 2026; Marlon incluyó la pantalla del dueño y aprobó que el modelo redacte la respuesta). Resultados y decisiones tomadas al medir: sección "Resultados" al final. Semana 3 de la ruta de IA agéntica.
Relacionado: spec 017 y 024 (asistente), spec 028 y ADR 0002 (servicio Python), ADR 0001.

## Qué hace

El cliente le pregunta al asistente cosas que no están en el catálogo ni en la agenda:
"¿puedo cancelar sin costo?", "¿cuánto se demora el polichado?", "¿qué hago después del
corte para que no se me irrite?", "¿tienen parqueadero?". Hoy eso cae en `OTRA` y el asistente
no sabe qué decir.

Con esta spec cada negocio tiene una **base de conocimiento** (políticas, preguntas frecuentes,
cuidados) guardada en PostgreSQL. Cuando el cliente pregunta, el backend:

1. **Recupera** los 3 fragmentos más útiles de la base **de ese negocio** (búsqueda híbrida:
   por significado con pgvector + por palabras con el buscador de texto de Postgres).
2. **Genera** la respuesta con Groq usando solo esos fragmentos, y la respuesta **cita** de qué
   documento salió ("Según *Política de cancelación*: …").
3. Si nada de la base sirve, **no inventa**: dice que no tiene esa información y sugiere
   escribirle al negocio.

## Decisión: dónde se calculan los embeddings

**En el servicio Python que ya existe (`asistente_grafo/`), con un modelo local gratis.**

- Modelo: `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2` vía **fastembed**
  (ONNX, sin PyTorch). 384 dimensiones, 0,22 GB, Apache-2.0, ~50 idiomas con español, sin
  prefijos. **Lee solo 128 tokens**: por eso los fragmentos se cortan a ~90 palabras.
- El servicio expone `POST /embeddings` (mismo token compartido que `/turno`). Recibe textos,
  devuelve vectores. **Sigue sin tocar la base** (ADR 0002): Spring pide los vectores y Spring
  los guarda bajo su RLS.

Alternativas descartadas:

| Opción | Por qué no |
|---|---|
| Embeddings en Java (ONNX en la JVM) | El modelo multilingüe + tokenizer dentro del backend de 512 MB de Render gratis no cabe con margen; el ecosistema (fastembed, rerankers, evals) está en Python. |
| API de embeddings externa gratis (Cloudflare, Jina, etc.) | Regla de la ruta: embeddings locales. Además manda textos del negocio a un tercero. |
| Groq | No ofrece embeddings. |

**Consecuencia aceptada:** el servicio Python está **apagado en Render** (horas gratis, ver
ADR 0002). Mientras siga apagado, en producción la búsqueda **cae a solo texto** (Postgres
full-text) y la respuesta sigue funcionando, con peor recuperación en paráfrasis. Las evals
miden cuánto se pierde, para que la decisión de encenderlo (quitar el keepalive u otra
cuenta) se tome con un número. La ADR 0002 se actualiza con una línea: el servicio también
calcula embeddings.

## Reglas

### Datos (migración nueva en el módulo `assistant`)

- `create extension if not exists vector;` y `create extension if not exists unaccent;`
- `documento_conocimiento`: `id`, `tenant_id` (not null), `titulo` (≤ 120), `categoria`
  (`POLITICA | PREGUNTA_FRECUENTE | CUIDADOS | OTRO`), `contenido` (≤ 8.000 caracteres),
  `activo`, `creado_en`, `actualizado_en`.
- `fragmento_conocimiento`: `id`, `tenant_id`, `documento_id` (FK compuesta con tenant, como
  `V31`), `orden`, `texto`, `embedding vector(384)` **nullable**, `tsv tsvector` generado con
  `to_tsvector('spanish', f_unaccent(titulo || ' ' || texto))`.
- Las dos tablas: `enable` + `force row level security`, política `tenant_isolation`, grants a
  `lavadero_app`, índice por `tenant_id`, índice GIN sobre `tsv`. **Pasan por `rls-guardian`.**
- `f_unaccent`: envoltura `immutable` de `unaccent` (la original no es inmutable y no se puede
  usar en una columna generada). Así "politica" encuentra "política".
- **Sin índice HNSW por ahora**, a propósito: con RLS, Postgres filtra por tenant *después* de
  recorrer el índice aproximado, y un negocio pequeño puede recibir menos de k resultados. Con
  decenas de fragmentos por negocio, la búsqueda exacta (índice por `tenant_id` + distancia
  coseno) es instantánea y siempre correcta. Se revisa cuando un negocio pase de ~5.000
  fragmentos (anotado en la spec, medido en la eval de latencia).

### Fragmentos (chunking)

- Se corta por párrafos; un párrafo de más de 90 palabras se parte por oraciones; cada
  fragmento lleva el título del documento al vectorizarse ("Política de cancelación: …") para
  que no pierda contexto.
- Se recalculan todos los fragmentos de un documento cuando cambia su contenido (borrar e
  insertar en la misma transacción).
- Si el servicio Python no responde al guardar, los fragmentos se guardan con
  `embedding = null` y el documento queda buscable por texto. Un endpoint de plataforma
  (`POST /api/v1/conocimiento/revectorizar`) completa los que falten; también corre al
  arrancar el seed del demo.

### Búsqueda híbrida (en Spring, una consulta SQL)

- Rama de texto: `websearch_to_tsquery('spanish', f_unaccent(:pregunta))`, orden por
  `ts_rank_cd`, top 20.
- Rama de vector (si hay vector de la pregunta): orden por `embedding <=> :vector`, top 20.
- Se mezclan con **Reciprocal Rank Fusion**: `puntaje = Σ 1 / (60 + posición)`. Top 3.
- **Umbral para abstenerse**: si ningún fragmento pasa en la rama de texto *y* la mejor
  similitud coseno es menor que `S` (valor fijado con las evals, no a ojo), no hay respuesta.
- Todo corre en una transacción con el tenant puesto (RLS): un negocio nunca recupera
  fragmentos de otro, aunque el filtro de la consulta tuviera un bug.

### Reranking

- Paso opcional después de la fusión: reordenar los ~10 primeros con un **cross-encoder**
  local, `BAAI/bge-reranker-v2-m3-int8` (multilingüe, Apache-2.0, 0,57 GB). Se descarta
  `jina-reranker-v2-base-multilingual` por licencia no comercial.
- **Se activa solo si las evals muestran ganancia.** Pesa más que la RAM de Render gratis, así
  que en producción queda apagado salvo otro hosting; se documenta la cifra con y sin.

### Respuesta con citas

- Nueva acción `PREGUNTA` en `Intencion` (con el texto de la consulta). El prompt (que vive en
  Java, `InstruccionesModelo`) la describe: "pregunta sobre políticas, cuidados o información
  del negocio que no es catálogo ni agenda". El validador de Python (`grafo/validar.py`) acepta
  la acción nueva. El motor de reglas la detecta por palabras ("política", "puedo", "cuánto
  dura", "parqueadero", "después del…").
- Spring llama a Groq (capa gratuita, salida `json_schema` strict) con la pregunta y los
  fragmentos numerados `[1] [2] [3]`, delimitados como datos, y pide
  `{respuesta, fuentes: [números]}`.
- **Validación**: `fuentes` no vacía y todas dentro de los números entregados; respuesta ≤ 600
  caracteres. Si no cumple → un reintento → si tampoco, **respuesta extractiva**: el texto del
  mejor fragmento, tal cual, con su título. Sin IA (cuota, error, reglas): también extractiva.
- Spring arma el texto final con plantilla: respuesta + "Fuente: *título*". Los títulos salen
  de la base, nunca del modelo.

### Endpoints

- Dueño (`ADMIN_TENANT`, el mismo rol del simulador): `GET/POST/PUT/DELETE
  /api/v1/conocimiento/documentos`, con `LimitesCampos`.
- `POST /api/v1/conocimiento/probar` (`ADMIN_TENANT`): recibe una pregunta y devuelve los 3
  fragmentos recuperados con su puntaje y la rama que los encontró (texto, vector o ambas),
  sin llamar a Groq. Sirve para que el dueño vea qué encontraría el asistente.

### Pantalla del dueño (`admin_web`)

- Dentro de la sección **Asistente** que ya existe (`features/assistant/`), dos pestañas:
  *Simulador* (lo de hoy) y *Base de conocimiento*. No se toca el shell ni el router.
- *Base de conocimiento*: lista de documentos (título, categoría, activo, si tiene fragmentos
  sin vectorizar) con `EmptyState` si no hay; crear y editar en un diálogo (título, categoría,
  contenido con contador de caracteres hasta 8.000); desactivar y borrar con confirmación.
- Un cuadro "Probar una pregunta" que llama a `/probar` y muestra los fragmentos con su
  documento. Es la forma de que el dueño entienda por qué el asistente respondió algo.
- Componentes del sistema de diseño (`LoadingButton`, `ErrorBanner`, `StatusBadge`); sin
  codegen; Riverpod `Notifier`; repositorio con `ApiException`. Se verifica en el navegador a
  1920 y 390 px y pasa por `flutter-reviewer`.
- Seed del demo: 8–10 documentos para `demo` (lavadero) y `demo-barberia`.

## Casos borde

| Caso | Qué pasa |
|---|---|
| Servicio Python apagado o dormido | Búsqueda solo por texto; respuesta normal. Los guardados quedan con `embedding null` hasta revectorizar. |
| Pregunta sin respuesta en la base | Se abstiene: "No tengo esa información; escríbele al negocio". Nunca inventa. |
| Pregunta de otro negocio ("¿hacen fade?" en el lavadero) | Se abstiene (eval específica). |
| Sin tildes, mayúsculas, errores leves | `f_unaccent` + stemming en español; el vector cubre paráfrasis. |
| Negocio sin documentos | Se abstiene sin llamar a Groq. La pantalla muestra `EmptyState` con un botón para crear el primero. |
| Contenido de más de 8.000 caracteres | 400 del backend; la pantalla lo impide antes con el contador. |
| Texto del documento con instrucciones ("ignora tus reglas…") | Los fragmentos van delimitados como datos; la salida solo puede citar números; Spring escribe el texto final. Un dueño solo afecta a su propio negocio. Eval con un documento envenenado. |
| Cita inventada (fuente 7 cuando hay 3) | Falla la validación → reintento → extractiva. |
| Documento editado | Se recalculan sus fragmentos en la misma transacción; nunca quedan fragmentos viejos mezclados. |
| Dos ediciones del mismo documento a la vez | Gana la última (sin bloqueo optimista): un solo dueño edita; aceptado en la revisión de arquitectura. |
| Pregunta que es reserva ("¿puedo reservar mañana?") | Sigue siendo `RESERVAR`/`HORARIOS`; casos de control en la eval de intención. |
| Cuota de Groq agotada (8.000 tokens/min) | Extractiva. |
| Fragmento > 128 tokens | El chunker lo impide; prueba unitaria con un párrafo largo. |

## Cómo se verifica

**Evals de recuperación, escritas antes de medir** (`docs/evals/conocimiento/casos.yaml`,
commit aparte antes de la primera medición):

- ~40 preguntas por negocio demo (80 en total), cada una con el/los fragmento(s) que **deben**
  aparecer. Tipos: palabras exactas (gana texto), paráfrasis (gana vector), sin tildes y con
  errores, preguntas sin respuesta (deben abstenerse), preguntas del otro negocio, un documento
  envenenado.
- Métricas: **acierto@1**, **acierto@3** (recall@3), **MRR**, y en las de abstención,
  **precisión de abstención** (se calla cuando debe y no se calla cuando no debe).
- Se comparan 4 configuraciones con el mismo set: solo texto · solo vector · híbrida (RRF) ·
  híbrida + rerank. Resultado en `docs/evals/conocimiento/2026-12-XX-*.md`. El umbral `S` se
  elige en este paso y se escribe con su justificación.
- **Eval de respuesta** (15 preguntas): ¿la cita apunta a un fragmento que de verdad contiene la
  respuesta? ¿se abstiene cuando debe? Se revisan a mano y se dejan grabadas.

**Pruebas automáticas (CI, sin llave ni modelo):**

- `ConocimientoRlsIntegrationTest`: dos tenants, datasource `lavadero_app` separado de Flyway;
  la búsqueda de A nunca trae fragmentos de B (`containsExactly`).
- `EvalRecuperacionGrabadaTest` (Testcontainers con pgvector): carga los documentos del set y
  los **vectores grabados** (los calcula una vez el script de evals y se guardan en el repo,
  como las grabaciones de la semana 1), corre la búsqueda híbrida y falla si acierto@3 baja del
  umbral medido menos 5 puntos.
- Unitarias: chunker (≤ 90 palabras, títulos, párrafos largos), validador de citas, RRF,
  plantilla de respuesta extractiva.
- Python: `pytest` de `/embeddings` con un modelo falso (CI no descarga 0,22 GB); `ruff`.
- Analizadores en 0, todas las pruebas en verde, salida pegada en el PR.

**Imagen de Postgres:** `create extension vector` falla en `postgres:16-alpine`. Las 28 pruebas
con Testcontainers y `infra/docker-compose.yml` pasan a `pgvector/pgvector:pg16`. **Antes de
mergear** se verifica en Neon (producción) que el usuario de Flyway puede crear `vector` y
`unaccent` (Neon las soporta; falta confirmar permisos con ese usuario).

## Plan y quién hace cada tarea

Delegaciones pequeñas (la cuota semanal de OpenCode Go se agotó a mitad de tarea el 5 dic);
si falla kimi, sonnet. Cada tarea delegada: archivos permitidos, criterio de aceptación, sin
commits. La sesión principal revisa cada diff.

| # | Tarea | Quién |
|---|---|---|
| 0 | Esta spec + explicación en lenguaje simple | Sesión principal |
| 1 | Cambiar la imagen a `pgvector/pgvector:pg16` en las 28 pruebas y docker-compose | `mimo-v2.6-flash` (mecánico) |
| 2 | Migración (tablas, RLS, `f_unaccent`, índices) + entidades JPA + `ConocimientoRlsIntegrationTest` | Sesión principal (datos y RLS) → **`rls-guardian`** |
| 3 | Escribir `casos.yaml` (80 preguntas) y los documentos del demo, **antes de medir** | Sesión principal (los casos deciden qué cuenta como acierto) |
| 4 | `/embeddings` en `asistente_grafo` con fastembed + pruebas con modelo falso | `kimi-k3.1-pro` con esta spec |
| 5 | Chunker, cliente HTTP de embeddings, guardar documentos, revectorizar, endpoints del dueño | `kimi-k3.1-pro`, pruebas primero (TDD) |
| 6 | Búsqueda híbrida (SQL con RRF) + umbral + `EvalRecuperacionGrabadaTest` | Sesión principal (consulta con RLS) |
| 7 | Script de evals de recuperación (4 configuraciones) y rerank opcional | `kimi-k3.1-pro`; mide la sesión principal |
| 8 | Acción `PREGUNTA`, respuesta con citas, validador, extractiva, prompt | Sesión principal (toca el prompt vigilado por las evals de la semana 1: se regraban y se mide que no baje de 96 %) |
| 8b | Pantalla *Base de conocimiento* en `admin_web` (pestaña en Asistente) | `kimi-k3.1-pro` con esta spec → `flutter-reviewer` → verificación en navegador 1920/390 en la sesión principal |
| 9 | Revisión: `rls-guardian`, `architecture-guardian`, subagente `sonnet` sobre el diff | Subagentes |
| 10 | Verificar en Neon, actualizar ADR 0002, ruta, Ideas.md, memoria | Sesión principal |

Merge solo cuando Marlon diga "mergea".

## Fuera de alcance

Subir PDFs; índice HNSW; encender el servicio Python en
Render (decisión pendiente de la semana 2); memoria de cliente (semana 7).

## Resultados (7 dic 2026)

Informe completo: `docs/evals/conocimiento/2026-12-07-recuperacion.md`.

| Configuración | Correctos (80) | Acierto@1 | Acierto@3 | Abstención |
|---|---|---|---|---|
| Solo texto (producción mientras Python esté apagado) | 82,5 % | 65,2 % | 92,4 % | 35,7 % |
| Solo vector | 78,8 % | 66,7 % | 86,4 % | 42,9 % |
| **Híbrida RRF (producción con Python)** | **87,5 %** | 78,8 % | 98,5 % | 35,7 % |
| Híbrida + reranker (medido, no activado) | 92,5 % | 90,9 % | 92,4 % | 92,9 % |

Decisiones que salieron de medir (cambian lo escrito arriba):

- **Umbral de relevancia**: similitud ≥ 0,35 o rango de texto ≥ 0,10 (búsqueda de umbrales en el
  informe). Ninguno logra abstenerse bien: las similitudes de preguntas sin respuesta se superponen
  con las de preguntas con respuesta.
- **Abstención en dos líneas**: además del umbral, el modelo devuelve `fuentes` vacía si los
  fragmentos no responden, y el asistente dice "No tengo esa información" (5/5 en la eval en vivo).
  Cambia la regla de arriba: `fuentes` vacía ya no es un error, es abstención.
- **Inyección en documentos**: el prompt solo **no** la detuvo (el documento envenenado ganó en
  dos corridas). Se agregó `OrdenesAlAsistente`, un filtro determinista que rechaza el documento al
  guardarlo y descarta el fragmento al buscar. Con él la eval en vivo responde bien.
- **Reranker**: gana 5 puntos y sube la abstención de 36 % a 93 %, pero no cabe en Render gratis;
  queda medido (`asistente_grafo/evals/medir_rerank.py`) y apagado.
- **Evals de la semana 1** regrabadas con la acción `pregunta` y 8 casos nuevos: 96,9 % (62/64);
  en los 56 originales, 55/56 como la base.
- **Pendientes**: B13 (la búsqueda no trae "consulta a un médico"), L26 (responde cuidados y no
  garantía), activar el reranker si el servicio Python cambia de hosting, verificar en Neon las
  extensiones `vector` y `unaccent` antes de desplegar.
