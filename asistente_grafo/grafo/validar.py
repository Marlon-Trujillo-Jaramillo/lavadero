"""Lo que el esquema JSON no garantiza de la intención. Es la misma regla que
`ValidadorIntencion` en Java: aquí sirve para el reintento; Spring vuelve a validar igual."""

import json
from datetime import date, datetime, time, timedelta

ACCIONES = (
    "servicios",
    "horarios",
    "reservar",
    "mis_reservas",
    "cancelar",
    "aclarar",
    "otra",
    "pregunta",
)
CAMPOS = ("accion", "servicio", "fecha", "hora", "numero_reserva")
DIAS_MAX = 60
HORA_MIN = time(5, 0)
HORA_MAX = time(22, 0)


def leer(texto: str | None) -> tuple[dict | None, list[str]]:
    """El JSON del modelo como intención, o los errores de por qué no se lee."""
    try:
        nodo = json.loads(texto or "")
    except json.JSONDecodeError as e:
        return None, [f"El JSON no se pudo leer: {e.msg}."]
    if not isinstance(nodo, dict):
        return None, ["El JSON no se pudo leer: se esperaba un objeto."]
    intencion = {campo: _limpio(nodo.get(campo)) for campo in CAMPOS}
    if intencion["accion"] not in ACCIONES:
        return None, [f"La acción {intencion['accion']!r} no existe."]
    numero = intencion["numero_reserva"]
    if numero is not None and (isinstance(numero, bool) or not isinstance(numero, int)):
        return None, ["numero_reserva debe ser un entero."]
    return intencion, []


def validar(intencion: dict, servicios: list[str], reservas: int, ahora: datetime) -> list[str]:
    errores: list[str] = []
    servicio = intencion.get("servicio")
    if servicio is not None and servicio.lower() not in (s.lower() for s in servicios):
        errores.append(
            f'El servicio "{servicio}" no existe. Los servicios son: {", ".join(servicios)}.'
        )
    fecha = _fecha(intencion.get("fecha"), errores)
    hora = _hora(intencion.get("hora"), errores)
    hoy = ahora.date()
    if fecha is not None:
        if fecha < hoy:
            errores.append(f"La fecha {fecha} ya pasó; hoy es {hoy}.")
        elif fecha > hoy + timedelta(days=DIAS_MAX):
            limite = hoy + timedelta(days=DIAS_MAX)
            errores.append(
                f"La fecha {fecha} está a más de {DIAS_MAX} días; "
                f"solo se reserva hasta el {limite}."
            )
    if hora is not None:
        if hora < HORA_MIN or hora > HORA_MAX:
            errores.append(f"La hora {hora:%H:%M} está fuera del horario (05:00 a 22:00).")
        elif fecha == hoy and hora <= ahora.time():
            errores.append(f"La hora {hora:%H:%M} de hoy ya pasó; ahora son las {ahora:%H:%M}.")
    numero = intencion.get("numero_reserva")
    if intencion["accion"] == "cancelar" and numero is not None and not 1 <= numero <= reservas:
        errores.append(
            f"La reserva número {numero} no existe: el cliente tiene {reservas} reservas próximas."
        )
    if intencion["accion"] == "reservar":
        for campo, nombre in (
            ("servicio", "el servicio"),
            ("fecha", "la fecha"),
            ("hora", "la hora"),
        ):
            if intencion.get(campo) is None:
                errores.append(f"Para reservar falta {nombre}.")
    return errores


def _limpio(valor):
    if isinstance(valor, str):
        valor = valor.strip()
        return valor or None
    return valor


def _fecha(texto: str | None, errores: list[str]) -> date | None:
    if texto is None:
        return None
    try:
        return date.fromisoformat(texto)
    except ValueError:
        errores.append(f"La fecha {texto!r} no tiene el formato AAAA-MM-DD.")
        return None


def _hora(texto: str | None, errores: list[str]) -> time | None:
    if texto is None:
        return None
    try:
        return time.fromisoformat(texto)
    except ValueError:
        errores.append(f"La hora {texto!r} no tiene el formato HH:MM.")
        return None
