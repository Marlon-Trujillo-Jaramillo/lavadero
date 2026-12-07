"""El grafo del asistente (spec 028).

    START → entender → validar ─┬─ sirve y es cancelar con número → pedir_confirmacion → esperar
               ▲                ├─ sirve (otra acción) ─────────────────────────────────► END
               └────────────────┤  no sirve y quedan intentos (reintento con los errores)
                                └─ no sirve y no quedan ──► sin_intencion ──────────────► END

`esperar` pausa el grafo con `interrupt()`. El checkpointer guarda la ficha bajo el thread_id
del cliente y el siguiente mensaje lo retoma con `Command(resume=mensaje)`.
"""

from datetime import datetime
from typing import Literal

from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.graph import END, START, StateGraph
from langgraph.types import Command, RetryPolicy, interrupt

from grafo import confirmacion, validar
from grafo.estado import Estado
from grafo.modelo import ErrorReintentable, Modelo

INTENTOS_MAX = 2


def construir(modelo: Modelo, checkpointer: BaseCheckpointSaver):
    def entender(estado: Estado) -> dict:
        respuesta = modelo(estado["mensajes"], estado["servicios"])
        uso = estado.get("uso") or {"entrada": 0, "salida": 0}
        return {
            "texto": respuesta.texto,
            "intentos": estado.get("intentos", 0) + 1,
            "uso": {
                "entrada": uso["entrada"] + respuesta.entrada,
                "salida": uso["salida"] + respuesta.salida,
            },
        }

    def validar_paso(estado: Estado) -> dict:
        intencion, errores = validar.leer(estado.get("texto"))
        if intencion is not None:
            errores = validar.validar(
                intencion,
                estado["servicios"],
                len(estado["reservas"]),
                datetime.fromisoformat(estado["ahora"]),
            )
        if not errores:
            return {"intencion": intencion, "errores": [], "resultado": _intencion(intencion)}
        # Reintento semántico: el modelo ve su respuesta y por qué no sirve.
        corregir = (
            "Tu respuesta tiene estos errores:\n- "
            + "\n- ".join(errores)
            + "\nResponde de nuevo solo el JSON, corregido."
        )
        return {
            "intencion": intencion,
            "errores": errores,
            "mensajes": estado["mensajes"]
            + [
                {"role": "assistant", "content": estado.get("texto") or ""},
                {"role": "user", "content": corregir},
            ],
        }

    def despues_de_validar(
        estado: Estado,
    ) -> Literal["entender", "sin_intencion", "pedir_confirmacion", "__end__"]:
        if estado["errores"]:
            return "entender" if estado["intentos"] < INTENTOS_MAX else "sin_intencion"
        intencion = estado["intencion"]
        if intencion["accion"] == "cancelar" and intencion["numero_reserva"] is not None:
            return "pedir_confirmacion"
        return END

    def sin_intencion(_: Estado) -> dict:
        return {"resultado": {"tipo": "sin_intencion"}}

    def pedir_confirmacion(estado: Estado) -> dict:
        # Guarda qué reserva se pregunta ANTES de pausar: al reanudar, LangGraph repite el nodo
        # que pausó desde el principio, y Spring puede mandar la lista de reservas ya cambiada.
        numero = estado["intencion"]["numero_reserva"]
        return {"pendiente": {"numeroReserva": numero, "inicio": estado["reservas"][numero - 1]}}

    def esperar(estado: Estado) -> Command[Literal["entender", "__end__"]]:
        pendiente = estado["pendiente"]
        # Primera vez: pausa y devuelve la pregunta. Al reanudar: devuelve el mensaje del cliente.
        respuesta = interrupt({"tipo": "confirmar_cancelacion", **pendiente})
        match confirmacion.clasificar(respuesta):
            case "si":
                resultado = {"tipo": "cancelacion_confirmada", **pendiente}
                return Command(goto=END, update={"pendiente": None, "resultado": resultado})
            case "no":
                resultado = {"tipo": "cancelacion_descartada"}
                return Command(goto=END, update={"pendiente": None, "resultado": resultado})
            case _:
                # Otra cosa: se olvida la cancelación y el mensaje se atiende como uno nuevo.
                return Command(goto="entender", update={"pendiente": None, "intentos": 0})

    grafo = StateGraph(Estado)
    grafo.add_node(
        "entender",
        entender,
        retry_policy=RetryPolicy(max_attempts=2, retry_on=ErrorReintentable),
    )
    grafo.add_node("validar", validar_paso)
    grafo.add_node("sin_intencion", sin_intencion)
    grafo.add_node("pedir_confirmacion", pedir_confirmacion)
    grafo.add_node("esperar", esperar)
    grafo.add_edge(START, "entender")
    grafo.add_edge("entender", "validar")
    grafo.add_conditional_edges("validar", despues_de_validar)
    grafo.add_edge("sin_intencion", END)
    grafo.add_edge("pedir_confirmacion", "esperar")
    return grafo.compile(checkpointer=checkpointer)


def _intencion(intencion: dict) -> dict:
    return {"tipo": "intencion", "intencion": intencion}
