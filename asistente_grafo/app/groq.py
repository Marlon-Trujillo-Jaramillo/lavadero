"""Groq (API compatible con OpenAI) con el mismo json_schema strict que usa Java (spec 024)."""

import httpx

from grafo.modelo import ErrorModelo, ErrorReintentable, RespuestaModelo
from grafo.validar import ACCIONES

URL = "https://api.groq.com/openai/v1/chat/completions"


class Groq:
    def __init__(self, api_key: str, modelo: str, cliente: httpx.Client | None = None):
        self._api_key = api_key
        self._modelo = modelo
        self._http = cliente or httpx.Client(timeout=httpx.Timeout(10.0, connect=5.0))

    def __call__(self, mensajes: list[dict], servicios: list[str]) -> RespuestaModelo:
        return self._enviar(self.peticion(mensajes, servicios))

    def json(self, mensajes: list[dict], nombre: str, esquema: dict) -> RespuestaModelo:
        """Cualquier salida estructurada (spec 031): json_schema strict con temperatura 0."""
        return self._enviar(
            {
                "model": self._modelo,
                "temperature": 0,
                "messages": mensajes,
                "response_format": {
                    "type": "json_schema",
                    "json_schema": {"name": nombre, "strict": True, "schema": esquema},
                },
            }
        )

    def _enviar(self, cuerpo: dict) -> RespuestaModelo:
        try:
            r = self._http.post(
                URL,
                headers={"Authorization": f"Bearer {self._api_key}"},
                json=cuerpo,
            )
        except httpx.TransportError as e:  # red y timeouts
            raise ErrorReintentable(type(e).__name__) from e
        if r.status_code >= 500:
            raise ErrorReintentable(f"HTTP {r.status_code}")
        if r.status_code != 200:  # 429 = cuota gratuita agotada: no se reintenta
            raise ErrorModelo(f"HTTP {r.status_code}")
        try:
            cuerpo = r.json()
            texto = cuerpo["choices"][0]["message"]["content"]
            uso = cuerpo.get("usage") or {}
        except (ValueError, KeyError, IndexError, TypeError) as e:
            raise ErrorModelo("respuesta sin contenido") from e
        return RespuestaModelo(texto, uso.get("prompt_tokens", 0), uso.get("completion_tokens", 0))

    def peticion(self, mensajes: list[dict], servicios: list[str]) -> dict:
        nulo = lambda tipo: {"type": [tipo, "null"]}  # noqa: E731
        propiedades = {
            "accion": {"type": "string", "enum": list(ACCIONES)},
            "servicio": {"type": ["string", "null"], "enum": [*servicios, None]},
            "fecha": nulo("string"),
            "hora": nulo("string"),
            "numero_reserva": nulo("integer"),
        }
        return {
            "model": self._modelo,
            "temperature": 0,
            "messages": mensajes,
            "response_format": {
                "type": "json_schema",
                "json_schema": {
                    "name": "intencion",
                    "strict": True,
                    "schema": {
                        "type": "object",
                        "properties": propiedades,
                        "required": list(propiedades),
                        "additionalProperties": False,
                    },
                },
            },
        }
