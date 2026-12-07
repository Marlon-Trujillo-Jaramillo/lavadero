import json
from pathlib import Path

import yaml

from app.embeddings import VectorizadorFastembed

RAIZ = Path(__file__).resolve().parents[2]
SEMILLAS = RAIZ / "backend/bootstrap/src/main/resources/demo/conocimiento"
EVALUACION = RAIZ / "docs/evals/conocimiento"


def _leer_yaml(ruta: Path) -> dict:
    return yaml.safe_load(ruta.read_text(encoding="utf-8"))


def _fragmentos(negocio: str, documentos: list[dict]) -> dict[str, str]:
    return {
        f"{negocio}/{documento['clave']}#{numero}": (
            f"{documento['titulo']}: {' '.join(parrafo.split())}"
        )
        for documento in documentos
        for numero, parrafo in enumerate(documento["parrafos"], start=1)
    }


def _registros(
    textos: dict[str, str], vectorizador: VectorizadorFastembed
) -> list[tuple[str, dict]]:
    claves = sorted(textos)
    vectores = vectorizador.vectorizar([textos[clave] for clave in claves])
    assert all(len(vector) == vectorizador.dimension for vector in vectores)
    return [
        (
            clave,
            {
                "texto": textos[clave],
                "vector": [round(valor, 6) for valor in vector],
            },
        )
        for clave, vector in zip(claves, vectores, strict=True)
    ]


def main() -> None:
    evaluacion = _leer_yaml(EVALUACION / "casos.yaml")
    fragmentos = {}
    for negocio in ("lavadero", "barberia"):
        semilla = _leer_yaml(SEMILLAS / f"{negocio}.yaml")
        documentos = semilla["documentos"]
        if negocio == "lavadero":
            documentos = [*documentos, *evaluacion["documentos_extra"]["lavadero"]]
        fragmentos.update(_fragmentos(negocio, documentos))
    preguntas = {caso["id"]: caso["pregunta"] for caso in evaluacion["casos"]}

    vectorizador = VectorizadorFastembed()
    assert vectorizador.dimension == 384
    grupos = (
        ("fragmentos", _registros(fragmentos, vectorizador), ","),
        ("preguntas", _registros(preguntas, vectorizador), ""),
    )
    lineas = [
        "{",
        f'  "modelo": {json.dumps(vectorizador.modelo)},',
        f'  "dimension": {vectorizador.dimension},',
    ]
    for nombre, registros, coma_grupo in grupos:
        lineas.append(f'  "{nombre}": {{')
        for indice, (clave, registro) in enumerate(registros):
            coma = "," if indice + 1 < len(registros) else ""
            clave_json = json.dumps(clave, ensure_ascii=False)
            registro_json = json.dumps(registro, ensure_ascii=False, separators=(",", ":"))
            lineas.append(f"    {clave_json}: {registro_json}{coma}")
        lineas.append(f"  }}{coma_grupo}")
    lineas.append("}")

    salida = EVALUACION / "vectores.json"
    salida.write_text("\n".join(lineas) + "\n", encoding="utf-8")
    print(f"Grabados {len(fragmentos)} fragmentos y {len(preguntas)} preguntas en {salida}")


if __name__ == "__main__":
    main()
