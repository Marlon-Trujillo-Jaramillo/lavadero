# ADR 0002: Un servicio en Python (FastAPI + LangGraph) para el flujo del asistente

## Estado

Aceptado (6 dic 2026). Spec: `docs/specs/028-asistente-grafo-langgraph.md`.

## Contexto

La ADR 0001 eligió un solo proceso Spring Boot porque una persona construye y opera todo, y
cada servicio nuevo es un despliegue, un pipeline y un punto de falla más. Esa razón sigue
vigente: esta ADR no la revierte, abre **una sola excepción acotada**.

El asistente (módulo `assistant`, spec 017 y 024) hoy hace en un método Java: pedirle al
modelo la intención en JSON → validarla → un reintento con los errores → si no sirve, motor de
reglas. Es un flujo de pasos con estado, escrito a mano con `if`. Lo que viene en la ruta de IA
(semana 2: pausar antes de cancelar y esperar la confirmación del cliente; semanas 5 y 7:
multiagente, memoria, routing) necesita **pausar un flujo a mitad, guardar dónde iba y
retomarlo en otro mensaje**. Hacer eso a mano en Java es escribir un motor de flujos propio.

Hay además una razón que no es técnica y se dice explícitamente: la ruta de aprendizaje
(`Ruta de aprendizaje - IA agéntica.md`) busca experiencia comprobable en **Python + LangGraph**,
que es lo que piden las vacantes de AI Engineer. Solo por el producto, hoy, seguir en Java sería
más simple.

Alternativas evaluadas:

1. **Seguir en Java** (máquina de estados propia, o LangGraph4j). Cero despliegues nuevos. Pero
   el ecosistema de agentes (LangGraph, evals, tracing con Langfuse) vive en Python, LangGraph4j
   es un port pequeño, y no deja la experiencia que la ruta busca.
2. **Mover todo el asistente a Python** (incluido reservar y cancelar). El servicio de Python
   tendría que leer y escribir la base: otra conexión con Row-Level Security que cuidar, otra
   copia de las reglas del negocio. Rechazado: la RLS es la garantía más importante del proyecto.
3. **Servicio Python que solo decide; Spring ejecuta** (elegida).

## Decisión

Se agrega `asistente_grafo/`: un servicio **FastAPI** con un grafo de **LangGraph** que recibe
la conversación y devuelve **qué quiere el cliente** (una intención) o **"espero confirmación"**.
Nada más. Fronteras:

- **No toca la base de datos ni tiene credenciales de ella.** No recibe ids de
  reservas ni de servicios: solo nombres del catálogo, la fecha y hora de inicio de las reservas
  próximas del cliente y la fecha de hoy, que le manda Spring.
- **No redacta textos para el cliente.** Spring sigue escribiendo todo con sus plantillas
  (`EjecutorIntencion`), valida la intención otra vez con `ValidadorIntencion` (nunca confía en
  lo que llega por red) y es quien reserva o cancela, dentro de su RLS.
- **El prompt sigue viviendo en Java** (`InstruccionesModelo`); Spring lo manda en cada llamada.
  Una sola fuente de verdad, y `EvalAsistenteGrabadoTest` lo sigue vigilando.
- **Spring lo llama por REST** con un token compartido en una cabecera; el servicio rechaza
  todo lo que no lo traiga.
- **Groq solo en la capa gratuita**, la misma llave que ya usa el backend.

## Despliegue en Render gratis

- Un segundo servicio en `render.yaml`: `runtime: python`, `plan: free`, `rootDir:
  asistente_grafo`, arranque `uvicorn`. Sin Docker: compila en segundos.
- El token se genera en Render (`generateValue: true`) y Spring lo lee del otro servicio con
  `fromService`, así no se copia a mano ni va al repo. La llave de Groq: `sync: false`, en el
  panel.
- Spring lo llama por la URL pública `https://<servicio>.onrender.com` (la red privada de Render
  no recibe tráfico en servicios gratis; **verificar al desplegar**).
- **Verificado al implementar (6 dic 2026):** las 750 horas gratis al mes son por cuenta, y
  `demo-keepalive` ya mantiene despierto el backend (~744 h en diciembre). Si se pasa del límite,
  Render suspende todos los servicios gratis hasta el mes siguiente. Por eso el servicio queda
  **comentado en `render.yaml`** (apagado) y el backend usa el camino de Java. Para encenderlo
  hay dos caminos: quitar el keepalive del backend, o desplegar el grafo en otra cuenta o en otro
  proveedor gratis.
- Costos y límites de la capa gratis (de la documentación de Render; verificar al desplegar):
  el servicio se duerme tras 15 min sin tráfico y despertar tarda del orden de un minuto; las
  horas gratis (750 al mes) son **por cuenta, compartidas** con el backend. Como solo despierta
  cuando alguien usa el asistente, el consumo esperado es bajo, pero hay que mirarlo el primer
  mes.
- CI: un job nuevo de GitHub Actions (`ruff` + `pytest`, sin llave: el modelo es falso en las
  pruebas), solo cuando cambia `asistente_grafo/`.

## Qué pasa si el servicio se cae (o está dormido)

**El cliente siempre recibe respuesta y nada se cancela sin confirmar.**

1. Spring llama con un tiempo máximo corto (6 s). Si no responde, responde error o está
   despertando, Spring usa **el camino de hoy**: Groq directo desde Java y, si eso falla, el
   motor de reglas. El cliente no se entera, salvo que la respuesta sale con `motor = "ia"` o
   `"reglas"` en vez de `"grafo"`.
2. La pausa de "¿confirmas que cancelo?" se guarda en memoria del proceso de Python. Si el
   servicio se reinicia o se duerme, esa pausa se pierde. El "sí" que llegue después entra como
   mensaje nuevo: con el historial firmado el grafo vuelve a entender "cancelar la #N" y **vuelve
   a preguntar**. Lo peor que pasa es preguntar dos veces, nunca cancelar sin confirmación en el
   grafo.
3. Mientras el servicio de Python no esté disponible, el camino de Java cancela como hoy (un
   "cancela la 2" explícito cancela la #2). Se acepta: es el comportamiento que ya está en
   producción, y el grafo es la mejora, no un requisito.
4. Un circuito simple: tras 3 fallas seguidas, Spring no llama al grafo durante 60 s, para no
   sumar 6 s de espera a cada mensaje mientras despierta.

## Ampliación (7 dic 2026, spec 029): también calcula embeddings

El mismo servicio expone `POST /embeddings` (mismo token): convierte textos en vectores con un
modelo local gratis (`paraphrase-multilingual-MiniLM-L12-v2` vía fastembed, ONNX, 384 dimensiones,
0,22 GB). La frontera no cambia: **no toca la base**. Spring le manda los textos y guarda los
vectores en Postgres (pgvector) bajo su RLS. Mientras el servicio esté apagado o dormido, la base
de conocimiento se busca solo por texto (Postgres full-text) y los fragmentos se guardan sin vector
hasta revectorizar. Las evals miden lo que se pierde: 82,5 % de casos correctos solo con texto
contra 87,5 % con la búsqueda híbrida (`docs/evals/conocimiento/2026-12-07-recuperacion.md`).

El reranker medido (`bge-reranker-v2-m3-int8`, 92,5 %) **no** se activa: pesa 0,57 GB y no cabe en
los 512 MB de Render gratis. Queda para cuando el servicio tenga otro hosting.

## Ampliación (11 dic 2026, spec 031): asistente del negocio con varios agentes

El mismo servicio atiende al **dueño** con un supervisor y tres trabajadores (agenda, inventario,
cobros) en LangGraph: el supervisor elige las áreas (`/negocio/ruta`) y los trabajadores corren en
paralelo con `Send` (`/negocio/responder`). La frontera no cambia:

- **Sigue sin tocar la base.** Spring arma una "foto" por área con los casos de uso existentes,
  bajo el tenant y el alcance de sucursal (sin sucursal asignada → 403 antes de gastar cuota), sin
  datos personales de clientes, y con los nombres de servicios e insumos pasados por el filtro de
  órdenes (`OrdenesAlAsistente`). Cada trabajador ve solo su foto.
- **Spring es el guardián de las cifras.** Cada trabajador responde `{texto, citas}`;
  `ValidadorCifrasNegocio` exige al menos una cita, que cada número salga de las filas citadas y
  que no haya enlaces, correos ni marcado. Si algo no cuadra, ese pedazo sale de una plantilla con
  los datos reales.
- **Sin el servicio (apagado en Render) responde un enrutador de reglas** con las mismas
  plantillas: la tarjeta funciona en el demo en línea.
- **No se agregó contrato de facturación al revés:** el asistente lee "por facturar" por un
  contrato opcional en `contracts/invoicing` (`ServiciosPorFacturar`), así ArchUnit sigue
  prohibiendo que `assistant` dependa de `invoicing`.
- **Agents SDK solo para comparar.** El mismo supervisor y los mismos trabajadores, con los mismos
  prompts, están escritos también con OpenAI Agents SDK sobre Groq (grupo `comparacion` de uv, fuera
  de `requirements.txt`; se activa con `NEGOCIO_AGENTS_SDK=1`). No se sirve en producción: LangGraph
  queda porque ya es el framework del servicio, expresa el reparto como grafo (`Send`) y la misma
  medición no mostró una razón para cambiar (`docs/evals/negocio/2026-12-11-comparacion.md`).
- **A2A solo en local.** El agente de inventario también se expone por A2A (tarjeta pública,
  JSON-RPC con el mismo token). No se despliega mientras el servicio siga apagado en Render.

## Consecuencias

**Positivas**
- El flujo del asistente queda como un grafo explícito (pasos, flechas, pausas), probado por
  partes y listo para crecer (multiagente, memoria) sin reescribir el caso de uso Java.
- La seguridad no cambia: la base, la RLS y las reglas del negocio siguen solo en Spring.
- Se compara con las mismas evals de la semana 1 (56 casos) antes de activarlo.

**Negativas / aceptadas**
- Un segundo lenguaje, despliegue, pipeline y archivo de dependencias que mantener.
- Un salto de red más: ~50–100 ms en caliente, y el primer mensaje tras dormir cae al camino de
  Java.
- La validación existe dos veces (Python para el reintento, Java como guardián). Si se separan,
  lo peor es un reintento de más o una intención rechazada por Java que cae a reglas, nunca una
  acción inválida.
- La pausa en memoria no sobrevive reinicios. Si hiciera falta, LangGraph tiene un guardado en
  Postgres (`PostgresSaver`); queda fuera de esta ADR porque metería tablas nuevas en la base
  y pasaría por el checklist de `rls-guardian`.
- Si el experimento no se justifica, se borra la carpeta, el servicio de Render y el adaptador:
  el camino de Java nunca dejó de existir.
