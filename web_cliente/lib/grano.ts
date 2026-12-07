/** Grano de papel compartido por las escenas (spec 028): se pinta encima, fijo en pantalla. */
import { ruido } from './tunel';

/** Un patrón de ruido fino (siempre el mismo) que da textura de papel. */
export function crearGrano(c: CanvasRenderingContext2D): CanvasPattern | null {
  const lado = 160;
  const cv = document.createElement('canvas');
  cv.width = lado;
  cv.height = lado;
  const g = cv.getContext('2d');
  if (!g) return null;
  const img = g.createImageData(lado, lado);
  for (let i = 0; i < lado * lado; i++) {
    const v = ruido(i, 71) > 0.5 ? 255 : 0;
    img.data[i * 4] = v;
    img.data[i * 4 + 1] = v;
    img.data[i * 4 + 2] = v;
    img.data[i * 4 + 3] = Math.round(ruido(i, 73) * 14);
  }
  g.putImageData(img, 0, 0);
  return c.createPattern(cv, 'repeat');
}
