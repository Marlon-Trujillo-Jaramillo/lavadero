/**
 * Coreografía del mostrador de OmniBiz (spec 028, escena 4): cuatro productos pasan por el lector,
 * el tiquete se imprime renglón a renglón y la existencia baja. Todo es función pura del progreso
 * p (0..1): al subir el scroll el producto vuelve y el papel se recoge. Coordenadas del mundo:
 * x crece a la derecha y la superficie del mostrador está en y = 0 (arriba es negativo).
 */
import { limitar, suave, tramo } from './oficio';

export { limitar, suave, tramo } from './oficio';

export interface Producto {
  nombre: string;
  /** Como sale en el papel térmico: mayúsculas y sin tildes. */
  tiquete: string;
  precio: number;
  /** Existencia antes de la venta. */
  existencia: number;
}

export const PRODUCTOS: readonly Producto[] = [
  { nombre: 'Café molido', tiquete: 'CAFE MOLIDO', precio: 16900, existencia: 12 },
  { nombre: 'Leche entera', tiquete: 'LECHE ENTERA', precio: 4600, existencia: 8 },
  { nombre: 'Pan tajado', tiquete: 'PAN TAJADO', precio: 7200, existencia: 4 },
  { nombre: 'Panela', tiquete: 'PANELA', precio: 3800, existencia: 9 },
];

/** Con esta existencia o menos, el rótulo se marca como stock bajo. */
export const BAJO = 3;
/** x del centro del vidrio del lector. */
export const X_LECTOR = 560;
/** x donde queda cada producto en la zona de empaque. */
export const X_EMPAQUE = [760, 838, 950, 1062] as const;
const X_ENTRA = -170;

const INICIO = 0.02;
const TRAMO = 0.19;
/** Dentro del tramo de un producto: llega al lector, se detiene, se escanea y sigue. */
const LLEGA_LECTOR = 0.42;
const ESCANEA = 0.5;
const SALE_LECTOR = 0.62;

const mezclar = (a: number, b: number, t: number): number => a + (b - a) * t;

/** 0..1: avance del producto i por su propio tramo. */
const tDe = (i: number, p: number): number => tramo(p, INICIO + i * TRAMO, INICIO + (i + 1) * TRAMO);

/** x del centro del producto i en p. */
export function productoX(i: number, p: number): number {
  const t = tDe(i, p);
  if (t <= LLEGA_LECTOR) return mezclar(X_ENTRA, X_LECTOR, suave(t / LLEGA_LECTOR));
  if (t <= SALE_LECTOR) return X_LECTOR;
  return mezclar(X_LECTOR, X_EMPAQUE[i]!, suave(tramo(t, SALE_LECTOR, 1)));
}

export const escaneado = (i: number, p: number): boolean => tDe(i, p) >= ESCANEA;

/** 0..1: intensidad de la línea roja sobre el producto i (solo mientras está en el lector). */
export function laser(i: number, p: number): number {
  const t = tDe(i, p);
  if (t < LLEGA_LECTOR || t > SALE_LECTOR) return 0;
  return limitar(1 - Math.abs(t - 0.52) / 0.1);
}

export const existencia = (i: number, p: number): number =>
  PRODUCTOS[i]!.existencia - (escaneado(i, p) ? 1 : 0);

export const totalDe = (p: number): number =>
  PRODUCTOS.reduce((s, prod, i) => s + (escaneado(i, p) ? prod.precio : 0), 0);

/** Último producto escaneado (0..3); antes del primero, 0. */
export const capituloDe = (p: number): number =>
  Math.max(0, PRODUCTOS.filter((_, i) => escaneado(i, p)).length - 1);

/** Pesos con punto de miles, sin espacio: $16.900. */
export const pesos = (n: number): string => '$' + String(n).replace(/\B(?=(\d{3})+(?!\d))/g, '.');

/** Caracteres por renglón del papel térmico. */
export const ANCHO_TIQUETE = 24;
const renglon = (izq: string, der: string): string => izq + der.padStart(ANCHO_TIQUETE - izq.length);

/** El tiquete completo, renglón por renglón. */
export function renglones(tienda: string): string[] {
  const total = PRODUCTOS.reduce((s, prod) => s + prod.precio, 0);
  return [
    tienda.toUpperCase(),
    'CAJA 1 · TIQUETE 0482',
    ...PRODUCTOS.map((prod) => renglon(prod.tiquete, pesos(prod.precio))),
    '-'.repeat(ANCHO_TIQUETE),
    renglon('TOTAL', pesos(total)),
    'EFECTIVO · SIN SEÑAL',
  ];
}

/** Renglones de cierre (raya, total y pie) que salen después del último producto. */
const CIERRE = 3;

/**
 * Cuántos renglones han salido de la impresora (con fracción: el papel avanza de a poco).
 * El encabezado ya está impreso; cada producto saca su renglón al escanearse; después, el cierre.
 */
export function avanceTiquete(p: number): number {
  const productos = PRODUCTOS.reduce((s, _, i) => s + tramo(tDe(i, p), ESCANEA, 0.7), 0);
  return 2 + productos + tramo(p, 0.76, 0.84) * CIERRE;
}

/** 0..1: el borde rasgado, al final del todo. */
export const rasgado = (p: number): number => tramo(p, 0.84, 0.88);

/** p en que el producto i queda escaneado. */
export const momentoEscaneo = (i: number): number => INICIO + (i + ESCANEA) * TRAMO;
