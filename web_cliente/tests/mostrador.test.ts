import { describe, expect, it } from 'vitest';
import {
  BAJO,
  PRODUCTOS,
  X_EMPAQUE,
  X_LECTOR,
  avanceTiquete,
  capituloDe,
  escaneado,
  existencia,
  laser,
  productoX,
  renglones,
  totalDe,
} from '@/lib/mostrador';

const muestras = Array.from({ length: 1001 }, (_, i) => i / 1000);
/** Primer p en que el producto i queda escaneado. */
const alEscanear = (i: number) => muestras.find((p) => escaneado(i, p))!;

describe('mostrador: los productos', () => {
  it('entran por la izquierda, terminan en su sitio de empaque y se saturan fuera de 0..1', () => {
    PRODUCTOS.forEach((_, i) => {
      expect(productoX(i, 0)).toBeLessThan(0);
      expect(productoX(i, 1)).toBe(X_EMPAQUE[i]);
      expect(productoX(i, -2)).toBe(productoX(i, 0));
      expect(productoX(i, 3)).toBe(productoX(i, 1));
    });
  });

  it('cada producto avanza sin devolverse y se escanea parado sobre el lector', () => {
    PRODUCTOS.forEach((_, i) => {
      const xs = muestras.map((p) => productoX(i, p));
      xs.forEach((x, k) => k > 0 && expect(x).toBeGreaterThanOrEqual(xs[k - 1]!));
      expect(productoX(i, alEscanear(i))).toBe(X_LECTOR);
    });
  });

  it('nunca hay dos productos sobre el lector, y se escanean en orden', () => {
    for (const p of muestras) {
      const encima = PRODUCTOS.filter((_, i) => Math.abs(productoX(i, p) - X_LECTOR) < 60);
      expect(encima.length).toBeLessThanOrEqual(1);
    }
    for (let i = 1; i < PRODUCTOS.length; i++) expect(alEscanear(i)).toBeGreaterThan(alEscanear(i - 1));
  });

  it('la línea roja solo se enciende mientras el producto está sobre el lector', () => {
    PRODUCTOS.forEach((_, i) => {
      const p = alEscanear(i);
      expect(laser(i, p)).toBeGreaterThan(0.5);
      expect(laser(i, 0)).toBe(0);
      expect(laser(i, 1)).toBe(0);
    });
  });
});

describe('mostrador: lo que anota OmniBiz', () => {
  it('la existencia baja en uno al escanear y vuelve al subir el scroll', () => {
    PRODUCTOS.forEach((prod, i) => {
      const p = alEscanear(i);
      expect(existencia(i, p - 0.001)).toBe(prod.existencia);
      expect(existencia(i, p)).toBe(prod.existencia - 1);
    });
  });

  it('solo el pan queda en stock bajo', () => {
    const bajos = PRODUCTOS.filter((_, i) => existencia(i, 1) <= BAJO).map((p) => p.nombre);
    expect(bajos).toEqual(['Pan tajado']);
  });

  it('el total acumula lo escaneado: 0 al empezar y $32.500 al final', () => {
    expect(totalDe(0)).toBe(0);
    expect(totalDe(1)).toBe(32500);
    const ts = muestras.map(totalDe);
    ts.forEach((t, k) => k > 0 && expect(t).toBeGreaterThanOrEqual(ts[k - 1]!));
  });

  it('el capítulo es el último producto escaneado (0..3)', () => {
    expect(capituloDe(0)).toBe(0);
    expect(capituloDe(1)).toBe(3);
    const caps = muestras.map(capituloDe);
    expect(new Set(caps)).toEqual(new Set([0, 1, 2, 3]));
    caps.forEach((c, k) => k > 0 && expect(c).toBeGreaterThanOrEqual(caps[k - 1]!));
    PRODUCTOS.forEach((_, i) => expect(capituloDe(alEscanear(i))).toBe(i));
  });
});

describe('mostrador: el tiquete', () => {
  const lineas = renglones('Tienda Doña Rosa');

  it('lleva encabezado, un renglón por producto con su precio y el total', () => {
    expect(lineas[0]).toBe('TIENDA DOÑA ROSA');
    expect(lineas.some((l) => l.startsWith('CAFE MOLIDO') && l.endsWith('$16.900'))).toBe(true);
    expect(lineas.find((l) => l.startsWith('TOTAL'))).toMatch(/\$32\.500$/);
    // Los renglones con precio tienen ancho fijo, como en el papel térmico.
    expect(new Set(lineas.filter((l) => l.includes('$')).map((l) => l.length)).size).toBe(1);
  });

  it('arranca con el encabezado impreso, crece sin devolverse y termina completo', () => {
    expect(avanceTiquete(0)).toBe(2);
    expect(avanceTiquete(1)).toBe(lineas.length);
    const as = muestras.map(avanceTiquete);
    as.forEach((a, k) => k > 0 && expect(a).toBeGreaterThanOrEqual(as[k - 1]!));
  });

  it('el renglón de un producto sale cuando se escanea, no antes', () => {
    PRODUCTOS.forEach((_, i) => {
      const p = alEscanear(i);
      expect(avanceTiquete(p - 0.001)).toBeLessThanOrEqual(2 + i);
      expect(avanceTiquete(p + 0.04)).toBeGreaterThan(2 + i);
    });
  });
});
