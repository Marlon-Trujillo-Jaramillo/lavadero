"""La versión con OpenAI Agents SDK (spec 031) contra un Groq simulado: sin red ni llave."""

import json

import httpx
import pytest

pytest.importorskip("agents")

from openai import AsyncOpenAI  # noqa: E402

from negocio import prompts  # noqa: E402
from negocio.con_agents_sdk import NegocioAgentsSdk, TransporteGroq  # noqa: E402

FOTO = {"filas": [{"id": "i1", "insumo": "Cera", "cantidad": 2}], "total": 1}


def groq_simulado(respuestas: list[dict], vistos: list[dict]) -> AsyncOpenAI:
    def responder(request: httpx.Request) -> httpx.Response:
        cuerpo = json.loads(request.content)
        vistos.append(cuerpo)
        contenido = respuestas.pop(0)
        return httpx.Response(
            200,
            json={
                "id": "x",
                "object": "chat.completion",
                "created": 0,
                "model": cuerpo["model"],
                "choices": [
                    {
                        "index": 0,
                        "finish_reason": "stop",
                        "message": {"role": "assistant", "content": json.dumps(contenido)},
                    }
                ],
                "usage": {"prompt_tokens": 50, "completion_tokens": 5, "total_tokens": 55},
            },
        )

    return AsyncOpenAI(
        api_key="x",
        base_url="https://groq.simulado/v1",
        http_client=httpx.AsyncClient(transport=TransporteGroq(httpx.MockTransport(responder))),
    )


def test_ruta_con_el_sdk_usa_el_mismo_prompt_y_salida_estructurada():
    vistos: list[dict] = []
    sdk = NegocioAgentsSdk(
        "x", "modelo", groq_simulado([{"areas": ["cobros"], "fuera_de_alcance": False}], vistos)
    )

    r = sdk.ruta("¿qué falta facturar?")

    assert r["areas"] == ["cobros"]
    assert r["uso"] == {"entrada": 50, "salida": 5, "llamadas": 1}
    assert vistos[0]["messages"][0]["content"] == prompts.SUPERVISOR
    assert vistos[0]["response_format"]["type"] == "json_schema"


def test_trabajador_del_sdk_reintenta_una_cita_inexistente():
    vistos: list[dict] = []
    sdk = NegocioAgentsSdk(
        "x",
        "modelo",
        groq_simulado(
            [{"texto": "Quedan 7.", "citas": ["i9"]}, {"texto": "Quedan 2.", "citas": ["i1"]}],
            vistos,
        ),
    )

    r = sdk.responder("¿qué compro?", {"inventario": FOTO}, "2026-12-09T10:00")

    assert r["respuestas"] == [{"area": "inventario", "texto": "Quedan 2.", "citas": ["i1"]}]
    assert r["uso"]["llamadas"] == 2
    assert "i9" in vistos[1]["messages"][-1]["content"]


def test_el_esquema_no_se_llama_final_output_porque_groq_gpt_oss_lo_rechaza():
    # Medido el 11 dic 2026: Groq + gpt-oss responde 400 json_validate_failed con el nombre
    # "final_output" que fija el SDK, y 200 con cualquier otro nombre.
    vistos: list[dict] = []
    sdk = NegocioAgentsSdk(
        "x", "modelo", groq_simulado([{"areas": ["cobros"], "fuera_de_alcance": False}], vistos)
    )

    sdk.ruta("¿qué falta facturar?")

    assert vistos[0]["response_format"]["json_schema"]["name"] == "Ruta"
