"""Mide el reranker (cross-encoder local) sobre los candidatos de la búsqueda híbrida (spec 029).

Los candidatos los exporta EvalRecuperacionGrabadaTest con -Peval.conocimiento.reporte=<archivo>.md
(escribe candidatos.json al lado). Se corre a mano; descarga el modelo la primera vez (~0,57 GB):

    uv run python -m evals.medir_rerank <candidatos.json> <informe.md>
"""

import json
import sys
import time
from pathlib import Path

from fastembed.rerank.cross_encoder import TextCrossEncoder

MODELO = "BAAI/bge-reranker-v2-m3-int8"


def metricas(casos, puntajes, umbral):
    bien = a1 = a3 = abst = con = sin = 0
    rr = 0.0
    for caso, ps in zip(casos, puntajes, strict=True):
        orden = sorted(zip(caso["candidatos"], ps, strict=True), key=lambda x: -x[1])
        top = [c["clave"] for c, p in orden if p >= umbral][:3]
        esperado = caso.get("esperado", [])
        if not esperado:
            sin += 1
            ok = not top
            abst += ok
        else:
            con += 1
            pos = next((i for i, k in enumerate(top) if k in esperado), -1)
            ok = pos >= 0
            a1 += pos == 0
            a3 += ok
            rr += 1 / (pos + 1) if ok else 0
        bien += ok
    n = len(casos)
    return bien / n, a1 / con, a3 / con, rr / con, abst / sin


def main(entrada: str, salida: str) -> None:
    casos = json.loads(Path(entrada).read_text(encoding="utf-8"))
    modelo = TextCrossEncoder(model_name=MODELO)
    inicio = time.perf_counter()
    puntajes = [
        list(modelo.rerank(c["pregunta"], [x["texto"] for x in c["candidatos"]]))
        if c["candidatos"]
        else []
        for c in casos
    ]
    ms = (time.perf_counter() - inicio) * 1000 / len(casos)
    filas = []
    for u in [x / 2 for x in range(-24, 13)]:
        filas.append((u, *metricas(casos, puntajes, u)))
    filas.sort(key=lambda f: -f[1])
    lineas = [
        f"Reranker `{MODELO}` sobre los 10 candidatos de la híbrida; {ms:.0f} ms por pregunta"
        " (CPU local).",
        "",
        "| Umbral | Correctos | Acierto@1 | Acierto@3 | MRR | Abstención |",
        "|---|---|---|---|---|---|",
    ]
    for u, c, a1, a3, mrr, ab in filas[:8]:
        lineas.append(
            f"| {u:.1f} | {100 * c:.1f} % | {100 * a1:.1f} % | {100 * a3:.1f} % | {mrr:.3f} |"
            f" {100 * ab:.1f} % |"
        )
    mejor = filas[0][0]
    lineas += ["", f"Fallos con umbral {mejor:.1f}:"]
    for caso, ps in zip(casos, puntajes, strict=True):
        orden = sorted(zip(caso["candidatos"], ps, strict=True), key=lambda x: -x[1])
        top = [(c["clave"], round(p, 2)) for c, p in orden if p >= mejor][:3]
        esperado = caso.get("esperado", [])
        ok = (not top) if not esperado else any(k in esperado for k, _ in top)
        if not ok:
            lineas.append(f"- {caso['id']} ({caso['tipo']}): {top}")
    Path(salida).write_text("\n".join(lineas) + "\n", encoding="utf-8")
    print("\n".join(lineas[:14]))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
