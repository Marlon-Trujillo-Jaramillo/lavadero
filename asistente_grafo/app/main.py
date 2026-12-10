"""API del grafo (spec 028). Solo Spring lo llama, con el token compartido."""

import hmac
import os
from typing import Annotated, Literal

from fastapi import Depends, FastAPI, Header, HTTPException
from langgraph.checkpoint.memory import InMemorySaver
from pydantic import BaseModel, Field

from app.embeddings import Vectorizador, VectorizadorFastembed
from app.groq import Groq
from grafo.construir import construir
from grafo.modelo import Modelo
from grafo.turno import Turnos
from negocio import a2a_inventario
from negocio.con_langgraph import ModeloJson, NegocioLangGraph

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


class PeticionEmbeddings(BaseModel):
    textos: list[Annotated[str, Field(min_length=1, max_length=2000)]] = Field(
        min_length=1, max_length=64
    )


Motor = Literal["langgraph", "agents_sdk"]
Area = Literal["agenda", "inventario", "cobros"]


class PeticionRuta(BaseModel):
    pregunta: str = Field(min_length=1, max_length=300)
    motor: Motor = "langgraph"


class FotoArea(BaseModel):
    filas: list[dict] = Field(max_length=60)
    total: int = Field(ge=0)


class PeticionResponder(BaseModel):
    pregunta: str = Field(min_length=1, max_length=300)
    ahora: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$")
    fotos: dict[Area, FotoArea]
    motor: Motor = "langgraph"


def crear_app(
    token: str,
    modelo: Modelo,
    vectorizador: Vectorizador | None = None,
    modelo_negocio: ModeloJson | None = None,
    negocio_sdk=None,
    url_base: str = "http://localhost:8000",
) -> FastAPI:
    if vectorizador is None:
        vectorizador = VectorizadorFastembed()
    checkpointer = InMemorySaver()
    turnos = Turnos(construir(modelo, checkpointer), checkpointer)
    app = FastAPI(title="asistente-grafo", docs_url=None, redoc_url=None, openapi_url=None)

    def autorizado(x_grafo_token: str = Header(default="")) -> None:
        if not token or not hmac.compare_digest(x_grafo_token, token):
            raise HTTPException(status_code=401)

    negocios = {"langgraph": NegocioLangGraph(modelo_negocio or modelo)}
    if negocio_sdk is not None:
        negocios["agents_sdk"] = negocio_sdk
    a2a_inventario.montar(app, negocios["langgraph"], token, url_base)

    def negocio(motor: str):
        if motor not in negocios:
            raise HTTPException(status_code=404, detail="motor no disponible")
        return negocios[motor]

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

    # Spec 031. Cualquier fallo del modelo es 503: Spring responde con su enrutador de reglas.
    @app.post("/negocio/ruta", dependencies=[Depends(autorizado)])
    def negocio_ruta(p: PeticionRuta) -> dict:
        motor = negocio(p.motor)
        try:
            return motor.ruta(p.pregunta)
        except Exception as e:
            raise HTTPException(status_code=503, detail="supervisor no disponible") from e

    @app.post("/negocio/responder", dependencies=[Depends(autorizado)])
    def negocio_responder(p: PeticionResponder) -> dict:
        motor = negocio(p.motor)
        fotos = {area: foto.model_dump() for area, foto in p.fotos.items()}
        try:
            return motor.responder(p.pregunta, fotos, p.ahora)
        except Exception as e:
            raise HTTPException(status_code=503, detail="agentes no disponibles") from e

    @app.post("/embeddings", dependencies=[Depends(autorizado)])
    def embeddings(p: PeticionEmbeddings) -> dict:
        try:
            vectores = vectorizador.vectorizar(p.textos)
        except Exception as e:
            raise HTTPException(status_code=503, detail="embeddings no disponibles") from e
        return {
            "modelo": vectorizador.modelo,
            "dimension": vectorizador.dimension,
            "vectores": vectores,
        }

    return app


def app_desde_entorno() -> FastAPI:
    modelo_embeddings = os.environ.get("EMBEDDINGS_MODELO")
    vectorizador = VectorizadorFastembed(modelo_embeddings) if modelo_embeddings else None
    llave = os.environ.get("GROQ_API_KEY", "")
    modelo = os.environ.get("GROQ_MODELO", "openai/gpt-oss-120b")
    sdk = None
    if os.environ.get("NEGOCIO_AGENTS_SDK") == "1":  # solo para la eval comparativa
        from negocio.con_agents_sdk import NegocioAgentsSdk

        sdk = NegocioAgentsSdk(llave, modelo)
    return crear_app(
        os.environ.get("GRAFO_TOKEN", ""),
        Groq(llave, modelo),
        vectorizador,
        negocio_sdk=sdk,
        url_base=os.environ.get("URL_BASE", "http://localhost:8000"),
    )
