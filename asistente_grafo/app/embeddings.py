import math
import os
import threading
from typing import Protocol

from fastembed import TextEmbedding

MODELO_DEFECTO = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"


class Vectorizador(Protocol):
    modelo: str
    dimension: int

    def vectorizar(self, textos: list[str]) -> list[list[float]]: ...


class VectorizadorFastembed:
    dimension = 384

    def __init__(self, modelo: str | None = None):
        self.modelo = modelo or os.environ.get("EMBEDDINGS_MODELO") or MODELO_DEFECTO
        self._modelo: TextEmbedding | None = None
        self._lock = threading.Lock()

    def vectorizar(self, textos: list[str]) -> list[list[float]]:
        if self._modelo is None:
            with self._lock:
                if self._modelo is None:
                    self._modelo = TextEmbedding(model_name=self.modelo)
        vectores = []
        for vector in self._modelo.embed(textos):
            valores = vector.tolist()
            norma = math.sqrt(sum(valor * valor for valor in valores))
            vectores.append([valor / norma for valor in valores] if norma else valores)
        return vectores
