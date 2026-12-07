"""API del grafo (spec 027). Solo Spring lo llama, con el token compartido."""

import hmac
import os
from typing import Literal

from fastapi import Depends, FastAPI, Header, HTTPException
from langgraph.checkpoint.memory import InMemorySaver
from pydantic import BaseModel, Field

from app.groq import Groq
from grafo.construir import construir
from grafo.modelo import Modelo
from grafo.turno import Turnos

MAX_MENSAJES = 30
MAX_TEXTO = 8000


class Mensaje(BaseModel):
    role: Literal["system", "user", "assistant"]
    content: str = Field(max_length=MAX_TEXTO)


class PeticionTurno(BaseModel):
    thread_id: str = Field(min_length=16, max_length=128)
    mensajes: list[Mensaje] = Field(min_length=2, max_length=MAX_MENSAJES)
    servicios: list[str] = Field(min_length=1, max_length=50)
    reservas: list[str] = Field(max_length=50)
    ahora: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$")


def crear_app(token: str, modelo: Modelo) -> FastAPI:
    checkpointer = InMemorySaver()
    turnos = Turnos(construir(modelo, checkpointer), checkpointer)
    app = FastAPI(title="asistente-grafo", docs_url=None, redoc_url=None, openapi_url=None)

    def autorizado(x_grafo_token: str = Header(default="")) -> None:
        if not token or not hmac.compare_digest(x_grafo_token, token):
            raise HTTPException(status_code=401)

    @app.get("/salud")
    def salud() -> dict:
        return {"estado": "ok"}

    @app.post("/turno", dependencies=[Depends(autorizado)])
    def turno(p: PeticionTurno) -> dict:
        if p.mensajes[-1].role != "user":
            raise HTTPException(status_code=422, detail="el último mensaje debe ser del cliente")
        return turnos.responder(
            p.thread_id, [m.model_dump() for m in p.mensajes], p.servicios, p.reservas, p.ahora
        )

    return app


def app_desde_entorno() -> FastAPI:
    return crear_app(
        os.environ.get("GRAFO_TOKEN", ""),
        Groq(
            os.environ.get("GROQ_API_KEY", ""),
            os.environ.get("GROQ_MODELO", "openai/gpt-oss-120b"),
        ),
    )
