import json

import httpx
import pytest
from fastapi.testclient import TestClient

from app.groq import Groq
from app.main import crear_app
from grafo.modelo import ErrorModelo, ErrorReintentable
from tests.test_grafo import ModeloFalso, intencion

TOKEN = "token-de-prueba"
CUERPO = {
    "thread_id": "hilo-de-prueba-0001",
    "mensajes": [
        {"role": "system", "content": "prompt"},
        {"role": "user", "content": "cancela la 2"},
    ],
    "servicios": ["Lavado básico"],
    "reservas": ["2026-12-10T09:00", "2026-12-12T16:00"],
    "ahora": "2026-12-09T10:00",
}


def cliente(*respuestas):
    return TestClient(crear_app(TOKEN, ModeloFalso(*respuestas)))


def test_salud_sin_token():
    assert cliente().get("/salud").status_code == 200


@pytest.mark.parametrize("cabeceras", [{}, {"X-Grafo-Token": "otro"}])
def test_turno_sin_token_valido_es_401(cabeceras):
    assert cliente().post("/turno", json=CUERPO, headers=cabeceras).status_code == 401


def test_sin_token_configurado_rechaza_todo():
    c = TestClient(crear_app("", ModeloFalso()))
    assert c.post("/turno", json=CUERPO, headers={"X-Grafo-Token": ""}).status_code == 401


def test_cancelar_y_confirmar_por_http():
    c = cliente(intencion("cancelar", numero=2))
    r = c.post("/turno", json=CUERPO, headers={"X-Grafo-Token": TOKEN}).json()
    assert r["tipo"] == "confirmar_cancelacion" and r["inicio"] == "2026-12-12T16:00"
    segundo = {**CUERPO, "mensajes": [*CUERPO["mensajes"], {"role": "user", "content": "sí"}]}
    r = c.post("/turno", json=segundo, headers={"X-Grafo-Token": TOKEN}).json()
    assert r["tipo"] == "cancelacion_confirmada"


def test_el_ultimo_mensaje_debe_ser_del_cliente():
    cuerpo = {**CUERPO, "mensajes": [*CUERPO["mensajes"], {"role": "assistant", "content": "x"}]}
    r = cliente().post("/turno", json=cuerpo, headers={"X-Grafo-Token": TOKEN})
    assert r.status_code == 422


def test_ahora_con_formato_invalido_es_422():
    r = cliente().post(
        "/turno", json={**CUERPO, "ahora": "mañana"}, headers={"X-Grafo-Token": TOKEN}
    )
    assert r.status_code == 422


def groq(manejador):
    return Groq("llave", "modelo", httpx.Client(transport=httpx.MockTransport(manejador)))


def test_groq_manda_el_esquema_estricto_y_lee_tokens():
    enviado = {}

    def manejador(request):
        enviado.update(json.loads(request.content))
        assert request.headers["Authorization"] == "Bearer llave"
        return httpx.Response(
            200,
            json={
                "choices": [{"message": {"content": intencion("servicios")}}],
                "usage": {"prompt_tokens": 7, "completion_tokens": 3},
            },
        )

    r = groq(manejador)([{"role": "user", "content": "hola"}], ["Fade"])
    assert (r.entrada, r.salida) == (7, 3)
    esquema = enviado["response_format"]["json_schema"]
    assert esquema["strict"] is True
    assert esquema["schema"]["properties"]["servicio"]["enum"] == ["Fade", None]


@pytest.mark.parametrize(
    ("respuesta", "error"),
    [
        (httpx.Response(429), ErrorModelo),
        (httpx.Response(401), ErrorModelo),
        (httpx.Response(503), ErrorReintentable),
        (httpx.Response(200, json={"choices": []}), ErrorModelo),
    ],
)
def test_groq_clasifica_los_errores(respuesta, error):
    with pytest.raises(error):
        groq(lambda _: respuesta)([], ["Fade"])


def test_groq_timeout_es_reintentable():
    def manejador(request):
        raise httpx.ReadTimeout("lento", request=request)

    with pytest.raises(ErrorReintentable):
        groq(manejador)([], ["Fade"])
