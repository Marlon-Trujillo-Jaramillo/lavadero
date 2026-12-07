/**
 * Geometría y coreografía de "El oficio" (spec 027): una nuca dibujada cabello por cabello
 * que se corta con el scroll. Todo es función pura del progreso p (0..1): al subir, el corte
 * se deshace exactamente igual. Coordenadas en un espacio de diseño de 1000 × 1200.
 */

export const ANCHO = 1000;
export const ALTO = 1200;

export const CABEZA = { cx: 500, cy: 520, rx: 300, ry: 360 } as const;
export const CORONILLA = { x: 500, y: 330 } as const;

/** Intervalos de p de cada fase; los capítulos de texto siguen estos límites. */
export const FASES = {
  linea: [0, 0.2],
  maquina: [0.2, 0.62],
  navaja: [0.62, 0.82],
  final: [0.82, 1],
} as const;

export const PASADAS = 5;
const X0 = 268;
const DX = 116;
/** Alto que sube la máquina en cada pasada (desde la línea de la nuca). */
const SUBIDA = 330;
/** Fracción de cada pasada que es subida; el resto es volver abajo a la siguiente. */
const SUBE = 0.74;
const NAVAJA_X: readonly [number, number] = [218, 782];

export interface Cabello {
  x: number;
  y: number;
  /** Dirección unitaria en que cae. */
  dx: number;
  dy: number;
  largo: number;
  /** Largo final con el degradado hecho. */
  corto: number;
  /** Altura sobre la línea de la nuca. */
  h: number;
  /** p en el que la máquina lo corta (Infinity si queda arriba sin tocar). */
  tCorte: number;
  curva: number;
  claro: boolean;
  /** 0..1: cuánto le pega la luz de borde dorada. */
  borde: number;
}

export interface Pose {
  visible: boolean;
  x: number;
  y: number;
  /** Grados. */
  rot: number;
  escala: number;
}

export const limitar = (v: number, a = 0, b = 1): number => Math.min(b, Math.max(a, v));
export const suave = (t: number): number => {
  const x = limitar(t);
  return x * x * (3 - 2 * x);
};
const mezclar = (a: number, b: number, t: number): number => a + (b - a) * t;

/** Progreso de p dentro de [a, b], saturado a 0..1. */
export const tramo = (p: number, a: number, b: number): number => limitar((p - a) / (b - a));

export function capituloDe(p: number): number {
  if (p <= FASES.linea[1]) return 0;
  if (p <= FASES.maquina[1]) return 1;
  if (p <= FASES.navaja[1]) return 2;
  return 3;
}

/** y de la línea de la nuca (el contorno) en x: más baja en el centro, sube hacia las orejas. */
export function lineaNuca(x: number): number {
  const d = limitar((x - CABEZA.cx) / 282, -1.15, 1.15);
  return 846 - 196 * d * d;
}

/** Pendiente de la línea de la nuca, en grados, para orientar la navaja. */
export const anguloNuca = (x: number): number =>
  (Math.atan2(lineaNuca(x + 1) - lineaNuca(x - 1), 2) * 180) / Math.PI;

function aleatorio(semilla: number): () => number {
  let s = semilla >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = s;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const pasadaDe = (x: number): number => limitar(Math.round((x - X0) / DX), 0, PASADAS - 1);

/** p en el que la máquina alcanza la altura h en la pasada k (subida con aceleración seno). */
function tiempoDeCorte(k: number, h: number): number {
  if (h >= SUBIDA - 4) return Infinity;
  const v = Math.acos(1 - (2 * Math.max(0, h)) / SUBIDA) / Math.PI;
  const [a, b] = FASES.maquina;
  return a + ((k + v * SUBE) / PASADAS) * (b - a);
}

function dentroDelPelo(x: number, y: number): boolean {
  const ex = (x - CABEZA.cx) / (CABEZA.rx + 6);
  const ey = (y - CABEZA.cy) / (CABEZA.ry + 4);
  if (ex * ex + ey * ey > 1) return false;
  // Sobre las orejas el pelo cubre los lados; más abajo manda la línea de la nuca.
  if (Math.abs(x - CABEZA.cx) > 284) return y < 500;
  return y < lineaNuca(x);
}

export function crearCabellos(): Cabello[] {
  const r = aleatorio(20261206);
  const lista: Cabello[] = [];
  const paso = 10;
  for (let gy = 150; gy < 880; gy += paso) {
    for (let gx = 190; gx < 812; gx += paso) {
      const x = gx + (r() - 0.5) * paso * 0.9;
      const y = gy + (r() - 0.5) * paso * 0.9;
      if (!dentroDelPelo(x, y)) continue;

      const vx = x - CORONILLA.x;
      const vy = y - CORONILLA.y;
      const d = Math.hypot(vx, vy) || 1;
      // Cae hacia abajo, abriéndose un poco desde la coronilla (nunca hacia arriba).
      const arriba = vy < 0;
      let dx = (vx / d) * (arriba ? 0.75 : 0.42) + (r() - 0.5) * 0.12;
      let dy = arriba ? (vy / d) * 0.35 + 0.45 : (vy / d) * 0.3 + 0.82;
      const n = Math.hypot(dx, dy);
      dx /= n;
      dy /= n;

      const h = lineaNuca(x) - y;
      // Sobre la coronilla el pelo se aleja de quien mira: se ve más corto (escorzo).
      const escorzo = limitar(1 + vy / 190, 0.32, 1);
      const largo = (58 + r() * 38 + (h < 160 ? 18 : 0)) * escorzo;
      const corto = mezclar(2.5, largo, Math.pow(suave(h / SUBIDA), 1.6));

      const e = Math.hypot((x - CABEZA.cx) / CABEZA.rx, (y - CABEZA.cy) / CABEZA.ry);
      const luz = 0.45 + 0.55 * limitar((x - 280) / 420);
      const borde = limitar((e - 0.8) / 0.2) * (y < 560 ? 1 : 0.35) * luz;

      lista.push({
        x,
        y,
        dx,
        dy,
        largo,
        corto,
        h,
        tCorte: tiempoDeCorte(pasadaDe(x), h),
        curva: (r() - 0.5) * 0.36 + (x - CABEZA.cx) * 0.0006,
        claro: r() < 0.16,
        borde,
      });
    }
  }
  // Primero los de abajo: los de raíz más alta caen por encima.
  return lista.sort((a, b) => b.y - a.y);
}

/** x de la navaja sobre el contorno en p. */
export function xNavaja(p: number): number {
  const [a, b] = FASES.navaja;
  return mezclar(NAVAJA_X[0], NAVAJA_X[1], suave(tramo(p, a + 0.035, b - 0.035)));
}

/** Largo del cabello en p: largo, luego degradado tras la máquina, y la navaja limpia el borde. */
export function largoDe(c: Cabello, p: number): number {
  const corte = c.tCorte === Infinity ? 0 : tramo(p, c.tCorte, c.tCorte + 0.006);
  let l = mezclar(c.largo, c.corto, corte);
  if (c.h < 16 && p > FASES.navaja[0]) {
    l *= 1 - limitar((xNavaja(p) - c.x) / 26);
  }
  return l;
}

/** 0..1 de la caída del mechón recién cortado, o -1 si no hay mechón cayendo. */
export function caidaDe(c: Cabello, p: number): number {
  if (c.tCorte === Infinity || p <= c.tCorte) return -1;
  const f = (p - c.tCorte) / 0.045;
  return f >= 1 ? -1 : f;
}

const OCULTA: Pose = { visible: false, x: X0, y: 1500, rot: 0, escala: 1 };

/** Dónde está la máquina (filo arriba, centro) en p. */
export function poseMaquina(p: number): Pose {
  const [a, b] = FASES.maquina;
  const inicioY = lineaNuca(X0) + 24;
  if (p < a) {
    const t = suave(tramo(p, 0.1, a));
    if (t <= 0) return OCULTA;
    return { visible: true, x: X0, y: mezclar(1480, inicioY, t), rot: mezclar(12, -4, t), escala: 1 };
  }

  const ultimaX = X0 + (PASADAS - 1) * DX;
  const arribaUltima = lineaNuca(ultimaX) - SUBIDA;
  if (p >= b) {
    const t = suave(tramo(p, b, b + 0.07));
    if (t >= 1) return { ...OCULTA, x: ultimaX };
    return { visible: true, x: mezclar(ultimaX, ultimaX + 140, t), y: mezclar(arribaUltima, 1550, t), rot: mezclar(-10, 18, t), escala: 1 };
  }

  const total = tramo(p, a, b) * PASADAS;
  const k = Math.min(PASADAS - 1, Math.floor(total));
  const u = total - k;
  const x = X0 + k * DX;
  if (u <= SUBE || k === PASADAS - 1) {
    const v = limitar(u / SUBE);
    const subida = (SUBIDA * (1 - Math.cos(Math.PI * v))) / 2;
    return { visible: true, x, y: lineaNuca(x) - subida + 24 * (1 - v), rot: -4 - 6 * v, escala: 1 };
  }
  // Vuelve abajo a la siguiente pasada, despegada de la cabeza (más grande = más cerca).
  const w = suave((u - SUBE) / (1 - SUBE));
  const nx = x + DX;
  return {
    visible: true,
    x: mezclar(x, nx, w),
    y: mezclar(lineaNuca(x) - SUBIDA, lineaNuca(nx) + 24, w),
    rot: mezclar(-10, -4, w),
    escala: 1 + 0.07 * Math.sin(Math.PI * w),
  };
}

/** Dónde está la navaja (punto del filo que toca el contorno) en p, con su opacidad. */
export function poseNavaja(p: number): Pose & { opacidad: number } {
  const [a, b] = FASES.navaja;
  if (p <= a || p >= b + 0.02) return { ...OCULTA, opacidad: 0 };
  const entra = suave(tramo(p, a, a + 0.035));
  const sale = suave(tramo(p, b - 0.03, b + 0.02));
  const xn = xNavaja(p);
  const x = xn - (1 - entra) * 260 + sale * 300;
  return {
    visible: true,
    x,
    y: lineaNuca(limitar(x, 150, 850)) + 2,
    rot: anguloNuca(limitar(x, 150, 850)),
    escala: 1,
    opacidad: entra * (1 - sale),
  };
}

/** Cuánto del contorno dorado está trazado (0..1) y su intensidad. */
export function estadoLinea(p: number): { trazado: number; intensidad: number } {
  const trazado = suave(tramo(p, 0.015, FASES.linea[1] - 0.015));
  const [a, b] = FASES.navaja;
  const intensidad =
    p < FASES.maquina[0]
      ? 0.95
      : p < a
        ? mezclar(0.95, 0.4, tramo(p, FASES.maquina[0], FASES.maquina[0] + 0.05))
        : p < b
          ? mezclar(0.4, 1, tramo(p, a + 0.03, b - 0.03))
          : mezclar(1, 0.32, tramo(p, b, b + 0.08));
  return { trazado, intensidad };
}

/** Posición (−0.25..1.25) del brillo dorado que cruza el corte terminado, o null. */
export function brilloFinal(p: number): number | null {
  const t = tramo(p, FASES.final[0] + 0.02, 0.985);
  return t <= 0 || t >= 1 ? null : mezclar(-0.25, 1.25, t);
}
