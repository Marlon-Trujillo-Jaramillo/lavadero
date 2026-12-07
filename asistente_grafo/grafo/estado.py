"""La ficha que viaja entre los pasos del grafo (spec 027)."""

from typing import TypedDict


class Uso(TypedDict):
    entrada: int
    salida: int


class Pendiente(TypedDict):
    numeroReserva: int
    inicio: str


class Estado(TypedDict, total=False):
    # Lo manda Spring en cada turno.
    mensajes: list[dict]  # [{"role": "system"|"user"|"assistant", "content": str}]
    servicios: list[str]  # nombres del catálogo
    reservas: list[str]  # inicio de cada reserva próxima ("2026-12-10T09:00"), en orden #1, #2…
    ahora: str  # fecha y hora de Colombia ("2026-12-09T10:00")
    # Lo llena el grafo.
    texto: str | None  # la última respuesta cruda del modelo
    intencion: dict | None
    errores: list[str]
    intentos: int
    uso: Uso
    pendiente: Pendiente | None  # la cancelación que espera un "sí"
    resultado: dict | None  # lo que se le devuelve a Spring


def uso_cero() -> Uso:
    return {"entrada": 0, "salida": 0}
