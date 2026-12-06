#!/usr/bin/env bash
set -euo pipefail

# USD por millón de tokens, openai/gpt-oss-120b en Groq (verificado en la página del modelo el 5 dic 2026)
PRECIO_ENTRADA=0.33
PRECIO_SALIDA=0.71

if [[ $# -lt 1 || $# -gt 2 ]]; then
  echo "Uso: scripts/eval-asistente.sh <etiqueta> [--grabar|--reglas]" >&2
  exit 2
fi

ETIQUETA="$1"
MODO="vivo"
if [[ $# -eq 2 ]]; then
  case "$2" in
    --grabar) MODO="grabar" ;;
    --reglas) MODO="reglas" ;;
    *)
      echo "Opción desconocida: $2" >&2
      exit 2
      ;;
  esac
fi

if [[ "$MODO" != "reglas" && -z "${LAVADERO_ASISTENTE_IA_API_KEY:-}" ]]; then
  echo "Falta LAVADERO_ASISTENTE_IA_API_KEY (sólo no se exige con --reglas)" >&2
  exit 1
fi

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$RAIZ/backend"
./gradlew :modules:assistant:evalAsistente \
  -Peval.modo="$MODO" \
  -Peval.etiqueta="$ETIQUETA" \
  -Peval.precioEntrada="$PRECIO_ENTRADA" \
  -Peval.precioSalida="$PRECIO_SALIDA"
