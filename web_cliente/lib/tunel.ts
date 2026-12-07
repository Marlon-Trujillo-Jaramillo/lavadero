/**
 * Geometría y coreografía del túnel de lavado (spec 028, escena 2): un carro de perfil cruza
 * cuatro arcos (espuma, enjuague, secado, brillo). Todo es función pura del progreso p (0..1):
 * al subir el scroll el lavado se deshace igual. Coordenadas del mundo en unidades de diseño:
 * x crece hacia la derecha (el sentido de avance) y el piso está en y = 0 (arriba es negativo).
 */
import { limitar, tramo } from './oficio';

export { limitar, suave, tramo } from './oficio';

/** Largo del carro, de la cola (x = 0) a la trompa. */
export const LARGO = 520;
/** x del mundo de cada arco: espuma, enjuague, secado y brillo. */
export const ESTACIONES = [700, 1400, 2100, 2800] as const;
export const NOMBRES = ['Espuma', 'Enjuague', 'Secado', 'Brillo'] as const;
export const RUEDAS = [110, 410] as const;
export const RADIO_RUEDA = 44;
/** Altura de la viga de los arcos. */
export const ALTO_ARCO = 330;

const X_INI = 60;
const X_FIN = ESTACIONES[3] + 140;
/** Desde aquí el carro ya está estacionado: el final queda quieto. */
const LLEGA = 0.94;
/** Ancho del borde suave con que un arco cambia el estado de la carrocería. */
const BORDE = 24;

const mezclar = (a: number, b: number, t: number): number => a + (b - a) * t;

/** x del mundo de la cola del carro en p. */
export const carroX = (p: number): number => mezclar(X_INI, X_FIN, tramo(p, 0, LLEGA));

/** Radianes que ha girado cada rueda: la distancia recorrida sobre el radio. */
export const giroRueda = (p: number): number => (carroX(p) - X_INI) / RADIO_RUEDA;

/** Último arco (0..3) que cruzó el centro del carro; antes del primero, 0. */
export function capituloDe(p: number): number {
  const centro = carroX(p) + LARGO / 2;
  const cruzados = ESTACIONES.filter((x) => x <= centro).length;
  return Math.max(0, cruzados - 1);
}

/** 0..1: cuánto ha pasado el punto u del carro (0 cola, 1 trompa) por el arco en x. */
export const paso = (u: number, p: number, x: number): number =>
  limitar((carroX(p) + u * LARGO - x) / BORDE + 0.5);

export interface Estado {
  sucio: number;
  espuma: number;
  mojado: number;
  brillo: number;
}

/** Estado de la carrocería en el punto u (0 cola, 1 trompa) en p. */
export function estadoDe(u: number, p: number): Estado {
  const [e, r, s, b] = ESTACIONES.map((x) => paso(u, p, x)) as [number, number, number, number];
  return { sucio: 1 - e, espuma: e * (1 - r), mojado: r * (1 - s), brillo: b };
}

/** 0..1: qué tan cerca está el carro del arco en x (los arcos se encienden al detectarlo). */
export function cercania(x: number, p: number): number {
  const cola = carroX(p);
  const fuera = Math.max(cola - 40 - x, x - (cola + LARGO + 60));
  return limitar(1 - fuera / 120);
}

/** Perfil superior del carro (cola → trompa), en coordenadas locales. */
export const PERFIL: readonly (readonly [number, number])[] = [
  [30, -82],
  [64, -110],
  [150, -114],
  [222, -174],
  [250, -180],
  [318, -180],
  [348, -170],
  [410, -120],
  [480, -112],
  [510, -90],
  [512, -52],
];

/** y del techo del carro en la x local; 0 (el piso) fuera del carro. */
export function techoDe(x: number): number {
  if (x < PERFIL[0]![0] || x > PERFIL[PERFIL.length - 1]![0]) return 0;
  for (let i = 1; i < PERFIL.length; i++) {
    const [x1, y1] = PERFIL[i]!;
    if (x <= x1) {
      const [x0, y0] = PERFIL[i - 1]!;
      return mezclar(y0, y1, (x - x0) / (x1 - x0));
    }
  }
  return 0;
}

/**
 * y del centro de un rodillo de radio r colgado en la x del mundo: baja hasta tocar el piso o
 * la carrocería (el punto más alto que tenga debajo), así sube y baja siguiendo el techo.
 */
export function alturaCepillo(x: number, p: number, r: number): number {
  const local = x - carroX(p);
  let y = 0;
  for (let dx = -r; dx <= r; dx += 2) {
    y = Math.min(y, Math.min(0, techoDe(local + dx)) - Math.sqrt(r * r - dx * dx));
  }
  return y;
}

/** Ruido determinista 0..1. */
export const ruido = (i: number, sal: number): number => {
  const v = Math.sin(i * 12.9898 + sal * 78.233) * 43758.5453;
  return v - Math.floor(v);
};

export interface Mancha {
  x: number;
  y: number;
  r: number;
}

/** n manchas (mugre, espuma o gotas) sobre la carrocería, siempre las mismas para la misma semilla. */
export function crearManchas(semilla: number, n: number): Mancha[] {
  return Array.from({ length: n }, (_, i) => {
    const x = mezclar(40, 500, ruido(i, semilla));
    const techo = techoDe(x);
    return { x, y: mezclar(techo + 6, -36, ruido(i, semilla + 0.5)), r: mezclar(4, 12, ruido(i, semilla + 0.25)) };
  });
}
