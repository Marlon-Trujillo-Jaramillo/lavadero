"""El agente de inventario expuesto por A2A (spec 031), para que otro agente lo llame sin
conocer este servicio. Solo local: el servicio está apagado en Render.

- Tarjeta pública en /.well-known/agent-card.json (dice qué sabe hacer y cómo autenticarse).
- JSON-RPC en /a2a/jsonrpc, con `Authorization: Bearer <GRAFO_TOKEN>`.
- Igual que en /negocio/responder, el agente no toca la base: el mensaje trae una parte de datos
  {pregunta, ahora, foto: {filas, total}} y responde texto + {texto, citas}. Quien lo llama
  revisa las citas y las cifras, como hace Spring.
"""

import asyncio
import hmac

from a2a.helpers.proto_helpers import (
    get_data_parts,
    new_data_part,
    new_message,
    new_text_message,
    new_text_part,
)
from a2a.server.agent_execution import AgentExecutor, RequestContext
from a2a.server.events import EventQueue
from a2a.server.request_handlers import DefaultRequestHandler
from a2a.server.routes import (
    add_a2a_routes_to_fastapi,
    create_agent_card_routes,
    create_jsonrpc_routes,
)
from a2a.server.tasks import InMemoryTaskStore
from a2a.types import (
    AgentCapabilities,
    AgentCard,
    AgentInterface,
    AgentSkill,
    HTTPAuthSecurityScheme,
    SecurityRequirement,
    SecurityScheme,
    StringList,
)
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field, ValidationError

RUTA_RPC = "/a2a/jsonrpc"


class FotoInventario(BaseModel):
    filas: list[dict] = Field(max_length=50)
    total: int = Field(ge=0)


class PeticionInventario(BaseModel):
    pregunta: str = Field(min_length=1, max_length=300)
    ahora: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$")
    foto: FotoInventario


def tarjeta(url_base: str) -> AgentCard:
    return AgentCard(
        name="Inventario de Lavadero",
        description="Responde qué insumos están en su mínimo o por debajo y cuánto queda de"
        " cada uno, a partir de la foto de inventario que le mandes. Cita las filas que usa.",
        version="1.0.0",
        capabilities=AgentCapabilities(streaming=False, push_notifications=False),
        default_input_modes=["application/json"],
        default_output_modes=["text/plain", "application/json"],
        skills=[
            AgentSkill(
                id="insumos-bajos",
                name="Insumos por comprar",
                description="Lee la foto de inventario y responde la pregunta del dueño.",
                tags=["inventario", "insumos"],
                examples=["¿Qué me falta comprar?", "¿Cuánta cera me queda?"],
                input_modes=["application/json"],
                output_modes=["text/plain", "application/json"],
            )
        ],
        supported_interfaces=[
            AgentInterface(
                protocol_binding="JSONRPC", protocol_version="1.0", url=url_base + RUTA_RPC
            )
        ],
        security_schemes={
            "token": SecurityScheme(
                http_auth_security_scheme=HTTPAuthSecurityScheme(scheme="bearer")
            )
        },
        security_requirements=[SecurityRequirement(schemes={"token": StringList()})],
    )


class EjecutorInventario(AgentExecutor):
    def __init__(self, negocio):
        self._negocio = negocio

    async def execute(self, context: RequestContext, event_queue: EventQueue) -> None:
        datos = get_data_parts(context.message.parts) if context.message else []
        try:
            p = PeticionInventario.model_validate(datos[0] if datos else None)
        except ValidationError:
            await event_queue.enqueue_event(
                new_text_message(
                    "Mándame una parte de datos con pregunta, ahora y foto {filas, total}.",
                    context_id=context.context_id,
                )
            )
            return
        try:
            resultado = await asyncio.to_thread(
                self._negocio.responder, p.pregunta, {"inventario": p.foto.model_dump()}, p.ahora
            )
            r = resultado["respuestas"][0]
        except Exception:  # modelo caído o sin respuesta: un mensaje claro, no un error opaco
            await event_queue.enqueue_event(
                new_text_message(
                    "El agente de inventario no pudo responder ahora.",
                    context_id=context.context_id,
                )
            )
            return
        await event_queue.enqueue_event(
            new_message(
                [
                    new_text_part(r["texto"]),
                    new_data_part({"texto": r["texto"], "citas": r["citas"]}),
                ],
                context_id=context.context_id,
            )
        )

    async def cancel(self, context: RequestContext, event_queue: EventQueue) -> None:
        return None  # responde en una sola vuelta: no hay nada en curso que cancelar


def montar(app: FastAPI, negocio, token: str, url_base: str) -> None:
    card = tarjeta(url_base)
    manejador = DefaultRequestHandler(
        agent_executor=EjecutorInventario(negocio),
        task_store=InMemoryTaskStore(),
        agent_card=card,
    )
    add_a2a_routes_to_fastapi(
        app,
        agent_card_routes=create_agent_card_routes(card),
        jsonrpc_routes=create_jsonrpc_routes(manejador, RUTA_RPC),
    )

    @app.middleware("http")
    async def autenticar_a2a(request: Request, call_next):
        if request.url.path.startswith("/a2a/"):
            esperado = f"Bearer {token}"
            recibido = request.headers.get("authorization", "")
            # En bytes: con str, una cabecera no ASCII lanza TypeError (500 en vez de 401).
            if not token or not hmac.compare_digest(
                recibido.encode("utf-8", "surrogateescape"), esperado.encode()
            ):
                return JSONResponse({"error": "no autorizado"}, status_code=401)
        return await call_next(request)
