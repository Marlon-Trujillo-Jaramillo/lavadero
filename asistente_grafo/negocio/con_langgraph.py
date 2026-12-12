"""Supervisor y trabajadores con LangGraph (spec 031).

Dos grafos, porque Spring arma las fotos solo de las áreas elegidas:

    ruta:       START → supervisor → END
    responder:  START ─┬─ Send(trabajador, agenda) ─────┐
                       ├─ Send(trabajador, inventario) ─┼─► END   (en paralelo; las respuestas
                       └─ Send(trabajador, cobros) ─────┘          se juntan con un reductor)

Cada trabajador ve solo su foto y tiene un reintento semántico si cita filas que no existen.
"""

import operator
from typing import Annotated, Protocol, TypedDict

from langgraph.graph import END, START, StateGraph
from langgraph.types import RetryPolicy, Send

from grafo.modelo import ErrorModelo, ErrorReintentable, RespuestaModelo
from negocio import prompts

INTENTOS_TRABAJADOR = 2


class ModeloJson(Protocol):
    def json(self, mensajes: list[dict], nombre: str, esquema: dict) -> RespuestaModelo: ...


def _sumar(a: dict, b: dict) -> dict:
    return {
        "entrada": a.get("entrada", 0) + b.get("entrada", 0),
        "salida": a.get("salida", 0) + b.get("salida", 0),
        "llamadas": a.get("llamadas", 0) + b.get("llamadas", 0),
    }


def _uso(r: RespuestaModelo) -> dict:
    return {"entrada": r.entrada, "salida": r.salida, "llamadas": 1}


class EstadoRuta(TypedDict, total=False):
    pregunta: str
    ruta: dict
    uso: dict


class EstadoRespuestas(TypedDict, total=False):
    pregunta: str
    ahora: str
    fotos: dict
    respuestas: Annotated[list, operator.add]
    uso: Annotated[dict, _sumar]


class TareaTrabajador(TypedDict):
    area: str
    pregunta: str
    ahora: str
    foto: dict


_REINTENTO = RetryPolicy(max_attempts=2, retry_on=ErrorReintentable)


def construir_ruta(modelo: ModeloJson):
    def supervisor(estado: EstadoRuta) -> dict:
        r = modelo.json(
            [
                {"role": "system", "content": prompts.SUPERVISOR},
                {"role": "user", "content": estado["pregunta"]},
            ],
            "ruta",
            prompts.ESQUEMA_RUTA,
        )
        ruta = prompts.ruta_valida(prompts.leer_json(r.texto))
        if ruta is None:
            raise ErrorModelo("el supervisor no devolvió una ruta válida")
        return {"ruta": ruta, "uso": _uso(r)}

    g = StateGraph(EstadoRuta)
    g.add_node("supervisor", supervisor, retry_policy=_REINTENTO)
    g.add_edge(START, "supervisor")
    g.add_edge("supervisor", END)
    return g.compile()


def construir_respuestas(modelo: ModeloJson):
    def repartir(estado: EstadoRespuestas) -> list[Send]:
        return [
            Send(
                "trabajador",
                {
                    "area": area,
                    "pregunta": estado["pregunta"],
                    "ahora": estado["ahora"],
                    "foto": estado["fotos"][area],
                },
            )
            for area in prompts.AREAS
            if area in estado["fotos"]
        ]

    def trabajador(tarea: TareaTrabajador) -> dict:
        mensajes = [
            {"role": "system", "content": prompts.sistema_trabajador(tarea["area"])},
            {
                "role": "user",
                "content": prompts.mensaje_trabajador(
                    tarea["pregunta"], tarea["foto"], tarea["ahora"]
                ),
            },
        ]
        uso = {"entrada": 0, "salida": 0, "llamadas": 0}
        respuesta = None
        for _ in range(INTENTOS_TRABAJADOR):
            r = modelo.json(mensajes, "respuesta", prompts.ESQUEMA_RESPUESTA)
            uso = _sumar(uso, _uso(r))
            respuesta = prompts.leer_json(r.texto)
            errores = prompts.errores_respuesta(respuesta, tarea["foto"])
            if not errores:
                break
            # Reintento semántico: ve su respuesta y por qué no sirve (como en la spec 028).
            mensajes = mensajes + [
                {"role": "assistant", "content": r.texto or ""},
                {
                    "role": "user",
                    "content": "Tu respuesta tiene estos errores:\n- "
                    + "\n- ".join(errores)
                    + "\nResponde de nuevo solo el JSON, corregido.",
                },
            ]
        # Si sigue mal, igual se devuelve: Spring la rechaza y usa la plantilla de esa área.
        respuesta = respuesta or {"texto": "", "citas": []}
        return {
            "respuestas": [
                {
                    "area": tarea["area"],
                    "texto": str(respuesta.get("texto") or ""),
                    "citas": [str(c) for c in respuesta.get("citas") or []],
                }
            ],
            "uso": uso,
        }

    g = StateGraph(EstadoRespuestas)
    g.add_node("trabajador", trabajador, retry_policy=_REINTENTO)
    g.add_conditional_edges(START, repartir, ["trabajador"])
    g.add_edge("trabajador", END)
    return g.compile()


class NegocioLangGraph:
    def __init__(self, modelo: ModeloJson):
        self._ruta = construir_ruta(modelo)
        self._respuestas = construir_respuestas(modelo)

    def ruta(self, pregunta: str) -> dict:
        final = self._ruta.invoke({"pregunta": pregunta})
        return {**final["ruta"], "uso": final["uso"]}

    def responder(self, pregunta: str, fotos: dict, ahora: str) -> dict:
        if not fotos:
            return {"respuestas": [], "uso": {"entrada": 0, "salida": 0, "llamadas": 0}}
        final = self._respuestas.invoke(
            {
                "pregunta": pregunta,
                "ahora": ahora,
                "fotos": fotos,
                "respuestas": [],
                "uso": {"entrada": 0, "salida": 0, "llamadas": 0},
            }
        )
        orden = {a: i for i, a in enumerate(prompts.AREAS)}
        return {
            "respuestas": sorted(final["respuestas"], key=lambda r: orden[r["area"]]),
            "uso": final["uso"],
        }
