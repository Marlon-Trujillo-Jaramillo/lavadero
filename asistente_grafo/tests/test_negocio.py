"""Asistente del negocio (spec 031): supervisor, trabajadores, endpoints y A2A, modelo falso."""

import json
import threading

import httpx
import pytest
from fastapi.testclient import TestClient

from app.groq import Groq
from app.main import crear_app
from grafo.modelo import ErrorModelo, RespuestaModelo
from negocio import prompts
from negocio.con_langgraph import NegocioLangGraph
from tests.test_grafo import ModeloFalso

TOKEN = "token-de-prueba"
AHORA = "2026-12-09T10:00"
FOTOS = {
    "agenda": {
        "filas": [{"id": "a1", "dia": "hoy", "hora": "10:30", "servicio": "Fade"}],
        "total": 1,
    },
    "inventario": {
        "filas": [{"id": "i1", "insumo": "Cera", "cantidad": 2, "minimo": 5, "bajo_minimo": True}],
        "total": 1,
    },
}


class ModeloJsonFalso:
    """Responde según quién pregunta (supervisor o el agente de un área) y guarda lo que vio."""

    def __init__(self, ruta=None, por_area=None):
        self.ruta = ruta
        self.por_area = {k: list(v) for k, v in (por_area or {}).items()}
        self.vistos: list[tuple[str, list[dict]]] = []
        self._candado = threading.Lock()

    def json(self, mensajes, nombre, esquema):
        sistema = mensajes[0]["content"]
        with self._candado:
            if sistema == prompts.SUPERVISOR:
                self.vistos.append(("supervisor", mensajes))
                if isinstance(self.ruta, Exception):
                    raise self.ruta
                return RespuestaModelo(json.dumps(self.ruta), 100, 10)
            area = next(a for a in prompts.AREAS if sistema == prompts.sistema_trabajador(a))
            self.vistos.append((area, mensajes))
            return RespuestaModelo(json.dumps(self.por_area[area].pop(0)), 200, 20)


def cliente(modelo):
    return TestClient(crear_app(TOKEN, ModeloFalso(), modelo_negocio=modelo))


def cabeceras():
    return {"X-Grafo-Token": TOKEN}


def test_la_ruta_sale_en_orden_fijo_y_sin_areas_desconocidas():
    modelo = ModeloJsonFalso(ruta={"areas": ["inventario", "agenda"], "fuera_de_alcance": False})

    r = NegocioLangGraph(modelo).ruta("¿cómo va mañana y qué compro?")

    assert r["areas"] == ["agenda", "inventario"]
    assert r["fuera_de_alcance"] is False
    assert r["uso"] == {"entrada": 100, "salida": 10, "llamadas": 1}


def test_fuera_de_alcance_no_deja_areas():
    modelo = ModeloJsonFalso(ruta={"areas": ["agenda"], "fuera_de_alcance": True})

    r = NegocioLangGraph(modelo).ruta("¿cuánto vendí?")

    assert r["areas"] == [] and r["fuera_de_alcance"] is True


def test_sin_areas_cuenta_como_fuera_de_alcance():
    modelo = ModeloJsonFalso(ruta={"areas": [], "fuera_de_alcance": False})

    assert NegocioLangGraph(modelo).ruta("hola")["fuera_de_alcance"] is True


def test_cada_trabajador_ve_solo_su_foto_y_corren_los_dos():
    modelo = ModeloJsonFalso(
        por_area={
            "agenda": [{"texto": "Hoy a las 10:30 tienes un Fade.", "citas": ["a1"]}],
            "inventario": [{"texto": "Quedan 2 de cera.", "citas": ["i1"]}],
        }
    )

    r = NegocioLangGraph(modelo).responder("¿cómo va hoy y qué compro?", FOTOS, AHORA)

    assert [x["area"] for x in r["respuestas"]] == ["agenda", "inventario"]
    assert r["uso"]["llamadas"] == 2
    vio = {area: mensajes[1]["content"] for area, mensajes in modelo.vistos}
    assert "Cera" not in vio["agenda"] and "Fade" not in vio["inventario"]


def test_una_cita_que_no_existe_se_reintenta_con_el_error():
    modelo = ModeloJsonFalso(
        por_area={
            "inventario": [
                {"texto": "Quedan 7.", "citas": ["i9"]},
                {"texto": "Quedan 2 de cera.", "citas": ["i1"]},
            ]
        }
    )

    r = NegocioLangGraph(modelo).responder(
        "¿qué compro?", {"inventario": FOTOS["inventario"]}, AHORA
    )

    assert r["respuestas"][0]["citas"] == ["i1"]
    assert r["uso"]["llamadas"] == 2
    reintento = modelo.vistos[-1][1][-1]["content"]
    assert "i9" in reintento


def test_si_el_reintento_tambien_falla_devuelve_la_respuesta_y_spring_decide():
    malo = {"texto": "Quedan 7.", "citas": ["i9"]}
    modelo = ModeloJsonFalso(por_area={"inventario": [malo, malo]})

    r = NegocioLangGraph(modelo).responder(
        "¿qué compro?", {"inventario": FOTOS["inventario"]}, AHORA
    )

    assert r["respuestas"][0]["citas"] == ["i9"]


def test_endpoints_piden_token():
    c = cliente(ModeloJsonFalso())

    assert c.post("/negocio/ruta", json={"pregunta": "hola"}).status_code == 401
    assert c.post("/negocio/responder", json={}).status_code == 401


def test_endpoint_ruta_y_responder():
    modelo = ModeloJsonFalso(
        ruta={"areas": ["inventario"], "fuera_de_alcance": False},
        por_area={"inventario": [{"texto": "Quedan 2 de cera.", "citas": ["i1"]}]},
    )
    c = cliente(modelo)

    ruta = c.post("/negocio/ruta", json={"pregunta": "¿qué compro?"}, headers=cabeceras())
    resp = c.post(
        "/negocio/responder",
        json={
            "pregunta": "¿qué compro?",
            "ahora": AHORA,
            "fotos": {"inventario": FOTOS["inventario"]},
        },
        headers=cabeceras(),
    )

    assert ruta.json()["areas"] == ["inventario"]
    assert resp.json()["respuestas"] == [
        {"area": "inventario", "texto": "Quedan 2 de cera.", "citas": ["i1"]}
    ]


def test_un_fallo_del_modelo_es_503_para_que_spring_use_reglas():
    c = cliente(ModeloJsonFalso(ruta=ErrorModelo("HTTP 429")))

    r = c.post("/negocio/ruta", json={"pregunta": "¿qué compro?"}, headers=cabeceras())

    assert r.status_code == 503


def test_un_area_desconocida_o_un_motor_sin_configurar_se_rechazan():
    c = cliente(ModeloJsonFalso())

    otra = c.post(
        "/negocio/responder",
        json={"pregunta": "x", "ahora": AHORA, "fotos": {"ventas": {"filas": [], "total": 0}}},
        headers=cabeceras(),
    )
    sdk = c.post(
        "/negocio/ruta", json={"pregunta": "x", "motor": "agents_sdk"}, headers=cabeceras()
    )

    assert otra.status_code == 422
    assert sdk.status_code == 404


def test_groq_json_manda_el_esquema_strict():
    vistos = []

    def responder(request):
        vistos.append(json.loads(request.content))
        return httpx.Response(
            200,
            json={
                "choices": [{"message": {"content": "{}"}}],
                "usage": {"prompt_tokens": 5, "completion_tokens": 1},
            },
        )

    groq = Groq("llave", "modelo", httpx.Client(transport=httpx.MockTransport(responder)))

    r = groq.json([{"role": "user", "content": "hola"}], "ruta", prompts.ESQUEMA_RUTA)

    formato = vistos[0]["response_format"]["json_schema"]
    assert formato["strict"] is True and formato["name"] == "ruta"
    assert (r.entrada, r.salida) == (5, 1)


# ---- A2A ----


def test_la_tarjeta_a2a_es_publica_y_declara_el_token():
    c = cliente(ModeloJsonFalso())

    tarjeta = c.get("/.well-known/agent-card.json").json()

    assert tarjeta["name"] == "Inventario de Lavadero"
    assert "token" in tarjeta["securitySchemes"]
    assert tarjeta["supportedInterfaces"][0]["url"].endswith("/a2a/jsonrpc")


def test_a2a_sin_token_es_401():
    c = cliente(ModeloJsonFalso())

    assert c.post("/a2a/jsonrpc", json={}).status_code == 401


def test_a2a_con_token_no_ascii_es_401_no_500():
    c = cliente(ModeloJsonFalso())

    r = c.post("/a2a/jsonrpc", json={}, headers={"Authorization": "Bearer ñandú".encode()})

    assert r.status_code == 401


@pytest.mark.anyio
async def test_a2a_de_punta_a_punta_con_el_cliente_del_sdk():
    from a2a.client import ClientConfig, ClientFactory
    from a2a.helpers.proto_helpers import get_data_parts, new_data_message
    from a2a.types import SendMessageRequest

    modelo = ModeloJsonFalso(
        por_area={"inventario": [{"texto": "Quedan 2 de cera.", "citas": ["i1"]}]}
    )
    app = crear_app(TOKEN, ModeloFalso(), modelo_negocio=modelo, url_base="http://prueba")
    transporte = httpx.ASGITransport(app=app)
    async with httpx.AsyncClient(
        transport=transporte,
        base_url="http://prueba",
        headers={"Authorization": f"Bearer {TOKEN}"},
    ) as http:
        cliente_a2a = await ClientFactory(
            ClientConfig(httpx_client=http, streaming=False)
        ).create_from_url("http://prueba")
        mensaje = new_data_message(
            {"pregunta": "¿qué compro?", "ahora": AHORA, "foto": FOTOS["inventario"]}, role=1
        )
        respuestas = [
            r async for r in cliente_a2a.send_message(SendMessageRequest(message=mensaje))
        ]

    datos = get_data_parts(respuestas[-1].message.parts)
    assert datos == [{"texto": "Quedan 2 de cera.", "citas": ["i1"]}]
    assert modelo.vistos[0][0] == "inventario"
