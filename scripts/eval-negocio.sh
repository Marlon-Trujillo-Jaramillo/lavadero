#!/usr/bin/env bash
set -euo pipefail

# Evals del asistente del negocio (spec 031).
# Uso: scripts/eval-negocio.sh <etiqueta> [--reglas|--langgraph|--agents-sdk]   (por defecto --langgraph)
# No pide llave de Groq: la tiene el servicio Python (asistente_grafo). Con --reglas no hace falta nada.

if [[ $# -lt 1 || $# -gt 2 ]]; then
  echo "Uso: scripts/eval-negocio.sh <etiqueta> [--reglas|--langgraph|--agents-sdk]" >&2
  exit 2
fi
ETIQUETA="$1"
OPCION="${2:---langgraph}"
case "$OPCION" in
  --reglas) MODO=reglas; MOTOR=langgraph ;;
  --langgraph) MODO=grabar; MOTOR=langgraph ;;
  --agents-sdk) MODO=grabar; MOTOR=agents_sdk ;;
  *) echo "Opción desconocida: $OPCION" >&2; exit 2 ;;
esac

if [[ "$MODO" == "grabar" ]]; then
  URL="${LAVADERO_ASISTENTE_GRAFO_URL:-http://localhost:8000}"
  if ! curl -fsS "$URL/salud" >/dev/null 2>&1; then
    cat >&2 <<MSG
El servicio de IA no responde en $URL/salud. Levántalo en otra terminal:
  cd asistente_grafo && GRAFO_TOKEN=token-local-eval GROQ_API_KEY=... [NEGOCIO_AGENTS_SDK=1] \\
    uv run --group comparacion uvicorn app.main:app_desde_entorno --factory
MSG
    exit 1
  fi
fi

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$RAIZ/backend"
./gradlew :modules:assistant:evalAsistente --tests '*EvalNegocioEnVivoTest' \
  -Peval.modo="$MODO" -Peval.motor="$MOTOR" -Peval.etiqueta="$ETIQUETA" \
  -Peval.precioEntrada=0.33 -Peval.precioSalida=0.71
