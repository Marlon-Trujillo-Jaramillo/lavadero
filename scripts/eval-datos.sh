#!/usr/bin/env bash
set -euo pipefail

# Evals de Text-to-SQL (spec 030) contra Groq, grabando cada respuesta para la prueba de CI.
# Uso: scripts/eval-datos.sh <etiqueta> [--sin-ejemplos]
# Necesita LAVADERO_ASISTENTE_IA_API_KEY y Docker (Testcontainers). Unos 15 min por corrida:
# la capa gratuita de Groq da 8.000 tokens por minuto y el evaluador espera lo que gasta.

if [[ $# -lt 1 || $# -gt 2 ]]; then
  echo "Uso: scripts/eval-datos.sh <etiqueta> [--sin-ejemplos]" >&2
  exit 2
fi
EJEMPLOS=true
if [[ $# -eq 2 ]]; then
  [[ "$2" == "--sin-ejemplos" ]] || { echo "Opción desconocida: $2" >&2; exit 2; }
  EJEMPLOS=false
fi
if [[ -z "${LAVADERO_ASISTENTE_IA_API_KEY:-}" ]]; then
  echo "Falta LAVADERO_ASISTENTE_IA_API_KEY" >&2
  exit 1
fi

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$RAIZ/backend"
./gradlew :modules:assistant:evalAsistente --tests '*EvalTextoSqlEnVivoTest' \
  -Peval.modo=grabar -Peval.etiqueta="$1" -Peval.ejemplos="$EJEMPLOS"
