"""El mismo supervisor y los mismos trabajadores con OpenAI Agents SDK (spec 031), solo para
comparar en la eval: no se sirve en producción. Usa Groq por su API compatible con OpenAI, así
que no hace falta una llave de OpenAI y cuesta lo mismo (capa gratuita).

Mismos prompts que LangGraph (negocio/prompts.py). Diferencias de forma:
- cada agente es un `Agent` con `output_type` (Pydantic) en vez de un nodo con json_schema a mano;
- los trabajadores corren en paralelo con `asyncio.gather`, no con `Send`;
- el reintento semántico se arma con `result.to_input_list()`.
"""

import asyncio
import json
from typing import Literal

import httpx
from pydantic import BaseModel

from negocio import prompts

URL_GROQ = "https://api.groq.com/openai/v1"


class Ruta(BaseModel):
    areas: list[Literal["agenda", "inventario", "cobros"]]
    fuera_de_alcance: bool


class RespuestaArea(BaseModel):
    texto: str
    citas: list[str]


def _uso(resultado) -> dict:
    u = resultado.context_wrapper.usage
    return {"entrada": u.input_tokens, "salida": u.output_tokens, "llamadas": u.requests}


def _sumar(a: dict, b: dict) -> dict:
    return {k: a.get(k, 0) + b.get(k, 0) for k in ("entrada", "salida", "llamadas")}


class TransporteGroq(httpx.AsyncBaseTransport):
    """El SDK llama "final_output" a todo esquema de salida, y Groq con gpt-oss responde 400
    (json_validate_failed) con ese nombre; con cualquier otro funciona (medido el 11 dic 2026).
    Este transporte lo renombra con el título del esquema antes de enviar."""

    def __init__(self, base: httpx.AsyncBaseTransport | None = None):
        self._base = base or httpx.AsyncHTTPTransport()

    async def handle_async_request(self, request: httpx.Request) -> httpx.Response:
        cuerpo = json.loads(request.content or b"{}") if request.method == "POST" else {}
        esquema = (cuerpo.get("response_format") or {}).get("json_schema")
        if esquema and esquema.get("name") == "final_output":
            esquema["name"] = esquema.get("schema", {}).get("title") or "salida"
            contenido = json.dumps(cuerpo).encode()
            cabeceras = {k: v for k, v in request.headers.items() if k != "content-length"}
            request = httpx.Request(
                request.method,
                request.url,
                headers=cabeceras,
                content=contenido,
                extensions=request.extensions,
            )
        return await self._base.handle_async_request(request)

    async def aclose(self) -> None:
        await self._base.aclose()


class NegocioAgentsSdk:
    def __init__(self, api_key: str, modelo: str, cliente=None):
        # Import perezoso: el paquete está en el grupo "comparacion", no en requirements.txt.
        from agents import (
            Agent,
            AsyncOpenAI,
            ModelSettings,
            OpenAIChatCompletionsModel,
            set_tracing_disabled,
        )

        set_tracing_disabled(True)  # el tracing por defecto manda datos a OpenAI
        cliente = cliente or AsyncOpenAI(
            api_key=api_key,
            base_url=URL_GROQ,
            max_retries=1,
            timeout=10.0,
            http_client=httpx.AsyncClient(transport=TransporteGroq(), timeout=10.0),
        )
        llm = OpenAIChatCompletionsModel(model=modelo, openai_client=cliente)
        ajustes = ModelSettings(temperature=0)
        self._supervisor = Agent(
            name="supervisor",
            instructions=prompts.SUPERVISOR,
            model=llm,
            model_settings=ajustes,
            output_type=Ruta,
        )
        self._trabajadores = {
            area: Agent(
                name=area,
                instructions=prompts.sistema_trabajador(area),
                model=llm,
                model_settings=ajustes,
                output_type=RespuestaArea,
            )
            for area in prompts.AREAS
        }

    def ruta(self, pregunta: str) -> dict:
        from agents import Runner

        resultado = asyncio.run(Runner.run(self._supervisor, pregunta))
        ruta = prompts.ruta_valida(resultado.final_output.model_dump())
        return {**ruta, "uso": _uso(resultado)}

    def responder(self, pregunta: str, fotos: dict, ahora: str) -> dict:
        async def todos():
            areas = [a for a in prompts.AREAS if a in fotos]
            return await asyncio.gather(
                *(self._trabajar(a, pregunta, fotos[a], ahora) for a in areas)
            )

        resultados = asyncio.run(todos()) if fotos else []
        uso = {"entrada": 0, "salida": 0, "llamadas": 0}
        for r in resultados:
            uso = _sumar(uso, r.pop("uso"))
        return {"respuestas": resultados, "uso": uso}

    async def _trabajar(self, area: str, pregunta: str, foto: dict, ahora: str) -> dict:
        from agents import Runner

        agente = self._trabajadores[area]
        entrada: str | list = prompts.mensaje_trabajador(pregunta, foto, ahora)
        uso = {"entrada": 0, "salida": 0, "llamadas": 0}
        respuesta: dict = {"texto": "", "citas": []}
        for _ in range(2):
            resultado = await Runner.run(agente, entrada)
            uso = _sumar(uso, _uso(resultado))
            respuesta = resultado.final_output.model_dump()
            errores = prompts.errores_respuesta(respuesta, foto)
            if not errores:
                break
            entrada = resultado.to_input_list() + [
                {
                    "role": "user",
                    "content": "Tu respuesta tiene estos errores:\n- "
                    + "\n- ".join(errores)
                    + "\nResponde de nuevo, corregido.",
                }
            ]
        return {"area": area, "texto": respuesta["texto"], "citas": respuesta["citas"], "uso": uso}
