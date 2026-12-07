import numpy as np
import pytest
from fastapi.testclient import TestClient

import app.main as main
from grafo.validar import leer
from tests.test_grafo import ModeloFalso

TOKEN = "token-de-prueba"
CABECERAS = {"X-Grafo-Token": TOKEN}


class VectorizadorFalso:
    modelo = "modelo-falso"
    dimension = 2

    def __init__(self, error: Exception | None = None):
        self.error = error
        self.textos_recibidos = []

    def vectorizar(self, textos: list[str]) -> list[list[float]]:
        if self.error:
            raise self.error
        self.textos_recibidos.append(list(textos))
        return [[float(indice), 0.0] for indice, _ in enumerate(textos, start=1)]


def cliente(vectorizador: VectorizadorFalso) -> TestClient:
    return TestClient(main.crear_app(TOKEN, ModeloFalso(), vectorizador=vectorizador))


def test_embeddings_sin_token_es_401():
    respuesta = cliente(VectorizadorFalso()).post("/embeddings", json={"textos": ["hola"]})

    assert respuesta.status_code == 401


@pytest.mark.parametrize(
    "textos",
    [
        [],
        ["texto"] * 65,
        ["x" * 2001],
    ],
    ids=["lista_vacia", "65_textos", "texto_de_2001_caracteres"],
)
def test_embeddings_rechaza_limites_invalidos(textos):
    respuesta = cliente(VectorizadorFalso()).post(
        "/embeddings", json={"textos": textos}, headers=CABECERAS
    )

    assert respuesta.status_code == 422


def test_embeddings_devuelve_vectores_en_orden_con_modelo_y_dimension():
    vectorizador = VectorizadorFalso()

    respuesta = cliente(vectorizador).post(
        "/embeddings", json={"textos": ["primero", "segundo"]}, headers=CABECERAS
    )

    assert respuesta.status_code == 200
    assert respuesta.json() == {
        "modelo": "modelo-falso",
        "dimension": 2,
        "vectores": [[1.0, 0.0], [2.0, 0.0]],
    }
    assert vectorizador.textos_recibidos == [["primero", "segundo"]]


def test_embeddings_error_interno_es_503_sin_filtrar_detalle():
    vectorizador = VectorizadorFalso(RuntimeError("ruta secreta del modelo"))

    respuesta = cliente(vectorizador).post(
        "/embeddings", json={"textos": ["hola"]}, headers=CABECERAS
    )

    assert respuesta.status_code == 503
    assert respuesta.json() == {"detail": "embeddings no disponibles"}
    assert "ruta secreta del modelo" not in respuesta.text


def test_crear_app_no_construye_text_embedding(monkeypatch):
    import app.embeddings as embeddings

    def constructor_prohibido(*args, **kwargs):
        raise AssertionError("TextEmbedding no debe construirse al crear la app")

    monkeypatch.setattr(embeddings, "TextEmbedding", constructor_prohibido)

    main.crear_app(TOKEN, ModeloFalso())


def test_vectorizador_fastembed_normaliza_l2_y_acepta_vector_cero(monkeypatch):
    import app.embeddings as embeddings

    class TextEmbeddingFalso:
        def __init__(self, model_name):
            self.model_name = model_name

        def embed(self, textos):
            return iter([np.array([3.0, 4.0]), np.array([0.0, 0.0])])

    monkeypatch.setattr(embeddings, "TextEmbedding", TextEmbeddingFalso)
    vectorizador = embeddings.VectorizadorFastembed("modelo-falso")

    assert vectorizador.vectorizar(["tres-cuatro", "cero"]) == [[0.6, 0.8], [0.0, 0.0]]


def test_app_desde_entorno_usa_modelo_de_embeddings(monkeypatch):
    class VectorizadorConfigurado(VectorizadorFalso):
        def __init__(self, modelo):
            super().__init__()
            self.modelo = modelo

    monkeypatch.setattr(main, "VectorizadorFastembed", VectorizadorConfigurado)
    monkeypatch.setenv("GRAFO_TOKEN", TOKEN)
    monkeypatch.setenv("EMBEDDINGS_MODELO", "modelo-desde-entorno")

    respuesta = TestClient(main.app_desde_entorno()).post(
        "/embeddings", json={"textos": ["hola"]}, headers=CABECERAS
    )

    assert respuesta.status_code == 200
    assert respuesta.json()["modelo"] == "modelo-desde-entorno"


def test_pregunta_es_una_accion_valida():
    intencion, errores = leer('{"accion": "pregunta"}')

    assert errores == []
    assert intencion is not None
    assert intencion["accion"] == "pregunta"
