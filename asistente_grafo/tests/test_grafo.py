import json
from datetime import UTC, datetime, timedelta

import pytest
from langgraph.checkpoint.memory import InMemorySaver

from grafo.construir import construir
from grafo.modelo import ErrorModelo, ErrorReintentable, RespuestaModelo
from grafo.turno import Turnos

SERVICIOS = ["Lavado básico", "Lavado premium"]
RESERVAS = ["2026-12-10T09:00", "2026-12-12T16:00"]
AHORA = "2026-12-09T10:00"


def intencion(accion, servicio=None, fecha=None, hora=None, numero=None):
    return json.dumps(
        {
            "accion": accion,
            "servicio": servicio,
            "fecha": fecha,
            "hora": hora,
            "numero_reserva": numero,
        }
    )


class ModeloFalso:
    """Devuelve (o lanza) lo que tenga en cola, en orden, y guarda lo que recibió."""

    def __init__(self, *respuestas):
        self.cola = list(respuestas)
        self.llamadas: list[list[dict]] = []

    def __call__(self, mensajes, servicios):
        self.llamadas.append(list(mensajes))
        siguiente = self.cola.pop(0)
        if isinstance(siguiente, Exception):
            raise siguiente
        return RespuestaModelo(siguiente, entrada=100, salida=10)


class Reloj:
    def __init__(self):
        self.ahora = datetime.now(UTC)

    def __call__(self):
        return self.ahora


def turnos(modelo, reloj=None):
    checkpointer = InMemorySaver()
    return Turnos(construir(modelo, checkpointer), checkpointer, reloj or Reloj())


def mensajes(*textos):
    return [{"role": "system", "content": "prompt"}] + [
        {"role": "user", "content": t} for t in textos
    ]


def turno(t, *textos, reservas=RESERVAS):
    return t.responder("hilo-1", mensajes(*textos), SERVICIOS, reservas, AHORA)


def test_intencion_valida_a_la_primera():
    modelo = ModeloFalso(intencion("reservar", "Lavado básico", "2026-12-10", "08:30"))
    r = turno(turnos(modelo), "lavado básico mañana 8:30")
    assert r["tipo"] == "intencion"
    assert r["intencion"]["servicio"] == "Lavado básico"
    assert r["uso"] == {"entrada": 100, "salida": 10}
    assert len(modelo.llamadas) == 1


def test_reintento_semantico_manda_los_errores_al_modelo():
    modelo = ModeloFalso(
        intencion("reservar", "Lavado básico", "2026-12-01", "08:30"),
        intencion("reservar", "Lavado básico", "2026-12-10", "08:30"),
    )
    r = turno(turnos(modelo), "lavado el 1")
    assert r["tipo"] == "intencion"
    assert r["uso"] == {"entrada": 200, "salida": 20}
    correccion = modelo.llamadas[1][-1]["content"]
    assert "ya pasó" in correccion


def test_dos_respuestas_invalidas_terminan_sin_intencion():
    modelo = ModeloFalso("no es json", "tampoco")
    assert turno(turnos(modelo), "hola")["tipo"] == "sin_intencion"


def test_retry_policy_reintenta_un_error_de_red():
    modelo = ModeloFalso(ErrorReintentable("timeout"), intencion("servicios"))
    assert turno(turnos(modelo), "precios")["tipo"] == "intencion"
    assert len(modelo.llamadas) == 2


def test_un_429_no_se_reintenta():
    modelo = ModeloFalso(ErrorModelo("429"), intencion("servicios"))
    assert turno(turnos(modelo), "precios")["tipo"] == "sin_intencion"
    assert len(modelo.llamadas) == 1


def test_cancelar_con_numero_pausa_y_pide_confirmacion():
    modelo = ModeloFalso(intencion("cancelar", numero=2))
    r = turno(turnos(modelo), "cancela la 2")
    assert r == {
        "tipo": "confirmar_cancelacion",
        "numeroReserva": 2,
        "inicio": "2026-12-12T16:00",
        "uso": {"entrada": 100, "salida": 10},
    }


def test_si_confirma_sin_llamar_al_modelo():
    modelo = ModeloFalso(intencion("cancelar", numero=2))
    t = turnos(modelo)
    turno(t, "cancela la 2")
    r = turno(t, "cancela la 2", "Sí, cancélala")
    assert r["tipo"] == "cancelacion_confirmada"
    assert r["numeroReserva"] == 2 and r["inicio"] == "2026-12-12T16:00"
    assert len(modelo.llamadas) == 1


def test_confirmada_conserva_la_reserva_que_se_pregunto_aunque_cambie_la_lista():
    t = turnos(ModeloFalso(intencion("cancelar", numero=2)))
    turno(t, "cancela la 2")
    r = turno(t, "cancela la 2", "dale", reservas=["2026-12-12T16:00"])
    assert r["inicio"] == "2026-12-12T16:00"


def test_no_descarta_la_cancelacion():
    t = turnos(ModeloFalso(intencion("cancelar", numero=1)))
    turno(t, "cancela la 1")
    assert turno(t, "cancela la 1", "mejor no")["tipo"] == "cancelacion_descartada"


def test_otra_cosa_olvida_la_cancelacion_y_atiende_el_mensaje():
    modelo = ModeloFalso(
        intencion("cancelar", numero=1), intencion("horarios", "Lavado básico", "2026-12-11")
    )
    t = turnos(modelo)
    turno(t, "cancela la 1")
    r = turno(t, "cancela la 1", "qué horarios hay el viernes para lavado básico?")
    assert r["tipo"] == "intencion" and r["intencion"]["accion"] == "horarios"
    # Y la cancelación ya no está pendiente: un "sí" ahora es un mensaje nuevo.
    modelo.cola.append(intencion("aclarar"))
    assert turno(t, "sí")["tipo"] == "intencion"


def test_confirmacion_vencida_se_procesa_como_mensaje_nuevo():
    reloj = Reloj()
    modelo = ModeloFalso(intencion("cancelar", numero=1), intencion("cancelar", numero=1))
    t = turnos(modelo, reloj)
    turno(t, "cancela la 1")
    reloj.ahora += timedelta(minutes=11)
    r = turno(t, "cancela la 1", "sí")
    # No cancela: vuelve a preguntar.
    assert r["tipo"] == "confirmar_cancelacion"
    assert len(modelo.llamadas) == 2


def test_reinicio_del_servicio_pierde_la_pausa_y_vuelve_a_preguntar():
    modelo = ModeloFalso(intencion("cancelar", numero=2), intencion("cancelar", numero=2))
    turno(turnos(modelo), "cancela la 2")
    reiniciado = turnos(modelo)  # otro proceso: memoria vacía
    assert turno(reiniciado, "cancela la 2", "sí")["tipo"] == "confirmar_cancelacion"


def test_cancelar_un_numero_que_no_existe_no_pide_confirmacion():
    modelo = ModeloFalso(intencion("cancelar", numero=5), intencion("cancelar", numero=5))
    assert turno(turnos(modelo), "cancela la 5")["tipo"] == "sin_intencion"


def test_cancelar_sin_numero_no_pide_confirmacion():
    r = turno(turnos(ModeloFalso(intencion("cancelar"))), "quiero cancelar")
    assert r["tipo"] == "intencion"


def test_los_hilos_de_dos_clientes_no_se_mezclan():
    modelo = ModeloFalso(intencion("cancelar", numero=1), intencion("aclarar"))
    t = turnos(modelo)
    t.responder("cliente-a", mensajes("cancela la 1"), SERVICIOS, RESERVAS, AHORA)
    r = t.responder("cliente-b", mensajes("sí"), SERVICIOS, RESERVAS, AHORA)
    assert r["tipo"] == "intencion"


@pytest.mark.parametrize(
    ("mensaje", "esperado"),
    [
        ("sí", "si"),
        ("Si, cancélala", "si"),
        ("DALE!", "si"),
        ("hágale", "si"),
        ("no", "no"),
        ("No, mejor no", "no"),
        ("déjala", "no"),
        ("no sé", "otra"),
        ("no quiero cancelar", "otra"),
        ("y el viernes?", "otra"),
    ],
)
def test_clasificar_respuesta(mensaje, esperado):
    from grafo.confirmacion import clasificar

    assert clasificar(mensaje) == esperado
