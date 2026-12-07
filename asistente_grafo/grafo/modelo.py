"""Lo que el grafo necesita de un modelo de lenguaje. El real es Groq (app/groq.py); en las
pruebas, uno falso con respuestas fijas."""

from dataclasses import dataclass
from typing import Protocol


@dataclass(frozen=True)
class RespuestaModelo:
    texto: str
    entrada: int = 0
    salida: int = 0


class ErrorReintentable(Exception):
    """Red, timeout o 5xx: el RetryPolicy del nodo vuelve a intentar."""


class ErrorModelo(Exception):
    """429 (cuota gratuita), 4xx o respuesta rara: no se reintenta."""


class Modelo(Protocol):
    def __call__(self, mensajes: list[dict], servicios: list[str]) -> RespuestaModelo: ...
