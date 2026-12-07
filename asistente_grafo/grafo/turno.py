"""Un turno del cliente: empieza el grafo o retoma la confirmación pendiente (spec 028)."""

import logging
from datetime import UTC, datetime, timedelta

from langgraph.types import Command

from grafo.estado import uso_cero
from grafo.modelo import ErrorModelo, ErrorReintentable

LOG = logging.getLogger(__name__)
VIGENCIA = timedelta(minutes=10)


class Turnos:
    def __init__(self, grafo, checkpointer, reloj=lambda: datetime.now(UTC)):
        self._grafo = grafo
        self._checkpointer = checkpointer
        self._reloj = reloj

    def responder(self, thread_id: str, mensajes, servicios, reservas, ahora: str) -> dict:
        config = {"configurable": {"thread_id": thread_id}}
        turno = {
            "mensajes": mensajes,
            "servicios": servicios,
            "reservas": reservas,
            "ahora": ahora,
            "intentos": 0,
            "uso": uso_cero(),
            "resultado": None,
        }
        if self._pendiente_vigente(config):
            # El último mensaje es la respuesta a "¿confirmas?". La pendiente ya guardó el inicio
            # de la reserva que se preguntó, así que se pueden mandar las reservas de ahora.
            entrada = Command(resume=mensajes[-1]["content"], update=turno)
        else:
            self._checkpointer.delete_thread(thread_id)
            entrada = {**turno, "pendiente": None}
        try:
            final = self._grafo.invoke(entrada, config)
        except (ErrorModelo, ErrorReintentable) as e:
            LOG.warning("Grafo: el modelo no respondió (%s: %s)", type(e).__name__, e)
            self._checkpointer.delete_thread(thread_id)
            return {"tipo": "sin_intencion", "uso": uso_cero()}
        uso = final.get("uso") or uso_cero()
        if final.get("__interrupt__"):
            # Pausado: la ficha queda guardada esperando el "sí".
            return {**final["__interrupt__"][0].value, "uso": uso}
        # Terminó: no hay nada que retomar, se libera la memoria del hilo.
        self._checkpointer.delete_thread(thread_id)
        return {**final["resultado"], "uso": uso}

    def _pendiente_vigente(self, config) -> bool:
        estado = self._grafo.get_state(config)
        if not estado.next or "esperar" not in estado.next:
            return False
        creado = datetime.fromisoformat(estado.created_at)
        return self._reloj() - creado <= VIGENCIA
