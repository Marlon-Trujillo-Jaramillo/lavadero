"""Cómo se lee la respuesta del cliente a "¿confirmas que cancelo…?". Sin modelo: una lista
cerrada. Lo que no esté en la lista no confirma nada (spec 027)."""

import re
import unicodedata

SI = {
    "si",
    "dale",
    "confirmo",
    "de una",
    "ok",
    "listo",
    "hagale",
    "cancelala",
    "si cancelala",
    "si confirmo",
    "claro",
    "por favor",
    "si por favor",
}
NO = {"no", "mejor no", "dejala", "no la canceles", "no gracias", "no canceles", "nada"}


def clasificar(mensaje: str) -> str:
    """ "si", "no" u "otra". Mira la primera frase: "sí, cancélala" es sí; "no sé" es otra."""
    primera = re.split(r"[,.!;\n]", _normal(mensaje), maxsplit=1)[0].strip()
    if primera in SI:
        return "si"
    if primera in NO:
        return "no"
    return "otra"


def _normal(texto: str) -> str:
    sin_tildes = unicodedata.normalize("NFKD", texto.lower())
    sin_tildes = "".join(c for c in sin_tildes if not unicodedata.combining(c))
    sin_tildes = re.sub(r"[¿¡?\"']", "", sin_tildes)
    return re.sub(r"\s+", " ", sin_tildes).strip()
