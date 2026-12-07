#!/usr/bin/env bash
# Genera los medios de la web de barbería (spec 026) a partir de los videos
# originales de Pexels, que no se versionan. Uso:
#   scripts/preparar-medios.sh <carpeta-con-originales>
# Espera 9738001.mp4 (entrada) y 34039157.mp4 (secuencia del fade).
set -euo pipefail
ORIG="${1:?carpeta con 9738001.mp4 y 34039157.mp4}"
DEST="$(cd "$(dirname "$0")/.." && pwd)/public/medios/barberia"
mkdir -p "$DEST/fade/1280" "$DEST/fade/720"

# Entrada: 8 s en loop, 1280x720, sin audio, arranque rápido.
ffmpeg -v error -y -ss 1 -t 8 -i "$ORIG/9738001.mp4" -an \
  -vf "scale=1280:-2,fps=24" -c:v libx264 -preset slow -crf 30 -pix_fmt yuv420p \
  -movflags +faststart "$DEST/hero.mp4"
ffmpeg -v error -y -ss 1.5 -i "$ORIG/9738001.mp4" -frames:v 1 -vf "scale=1280:-2" -q:v 4 "$DEST/hero.jpg"

# Secuencia del fade: 90 cuadros repartidos en todo el clip.
DUR=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$ORIG/34039157.mp4")
FPS=$(python3 -c "print(90/$DUR)")
# ffmpeg de Homebrew no trae libwebp: PNG temporal y cwebp (paquete webp).
TMP="$(mktemp -d)"
for W in 1280 720; do
  ffmpeg -v error -y -i "$ORIG/34039157.mp4" -an -vf "fps=$FPS,scale=$W:-2" \
    -frames:v 90 "$TMP/%03d-$W.png"
  for f in "$TMP"/*-"$W".png; do
    n="$(basename "$f" "-$W.png")"
    cwebp -quiet -q 62 -m 6 "$f" -o "$DEST/fade/$W/$n.webp"
    rm "$f"
  done
done
rmdir "$TMP"
echo "Listo: $DEST"
