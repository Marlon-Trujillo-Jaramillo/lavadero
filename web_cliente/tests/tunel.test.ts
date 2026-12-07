import { describe, expect, it } from 'vitest';
import {
  ESTACIONES,
  LARGO,
  alturaCepillo,
  capituloDe,
  carroX,
  crearManchas,
  estadoDe,
  giroRueda,
  techoDe,
} from '@/lib/tunel';

describe('túnel: recorrido y capítulos', () => {
  it('el carro avanza con p y se satura fuera de 0..1', () => {
    expect(carroX(0.5)).toBeGreaterThan(carroX(0.2));
    expect(carroX(-1)).toBe(carroX(0));
    expect(carroX(2)).toBe(carroX(1));
  });

  it('arranca antes de la espuma y termina después del brillo', () => {
    expect(carroX(0) + LARGO).toBeLessThan(ESTACIONES[0]);
    expect(carroX(1)).toBeGreaterThan(ESTACIONES[3]);
  });

  it('el capítulo es el último arco que alcanzó el centro del carro', () => {
    expect(capituloDe(0)).toBe(0);
    expect(capituloDe(1)).toBe(3);
    const caps = Array.from({ length: 101 }, (_, i) => capituloDe(i / 100));
    expect(new Set(caps)).toEqual(new Set([0, 1, 2, 3]));
    caps.forEach((c, i) => i > 0 && expect(c).toBeGreaterThanOrEqual(caps[i - 1]!));
  });

  it('la rueda gira según la distancia recorrida', () => {
    expect(giroRueda(0)).toBe(0);
    expect(giroRueda(1)).toBeGreaterThan(giroRueda(0.5));
  });
});

describe('túnel: lo que le pasa a cada punto del carro', () => {
  it('en p = 0 todo está sucio y seco; en p = 1 limpio, seco y brillante', () => {
    for (const u of [0, 0.5, 1]) {
      expect(estadoDe(u, 0)).toMatchObject({ sucio: 1, espuma: 0, mojado: 0, brillo: 0 });
      expect(estadoDe(u, 1)).toMatchObject({ sucio: 0, espuma: 0, mojado: 0, brillo: 1 });
    }
  });

  it('el frente entra primero: a mitad de la espuma, el frente tiene espuma y la cola sigue sucia', () => {
    const p = [...Array(1000).keys()].map((i) => i / 1000).find((q) => carroX(q) + LARGO / 2 >= ESTACIONES[0])!;
    expect(estadoDe(1, p).espuma).toBe(1);
    expect(estadoDe(0, p).sucio).toBe(1);
  });

  it('las fases no se pisan: tras el enjuague hay gotas y no espuma', () => {
    const p = [...Array(1000).keys()].map((i) => i / 1000).find((q) => carroX(q) >= ESTACIONES[1] + 20)!;
    expect(estadoDe(0.5, p)).toMatchObject({ espuma: 0, mojado: 1, sucio: 0 });
  });

  it('el lavado se deshace igual al volver (función pura de p)', () => {
    expect(estadoDe(0.3, 0.41)).toEqual(estadoDe(0.3, 0.41));
  });
});

describe('túnel: el dibujo', () => {
  it('el techo es más alto en la cabina que en el capó', () => {
    expect(techoDe(LARGO * 0.55)).toBeLessThan(techoDe(LARGO * 0.9));
    expect(techoDe(-50)).toBe(0);
  });

  it('las manchas son deterministas y caen sobre el carro', () => {
    const a = crearManchas(7, 40);
    expect(a).toEqual(crearManchas(7, 40));
    a.forEach((m) => {
      expect(m.x).toBeGreaterThanOrEqual(0);
      expect(m.x).toBeLessThanOrEqual(LARGO);
      expect(m.y).toBeGreaterThanOrEqual(techoDe(m.x));
    });
  });
});

describe('túnel: el cepillo de rodillo', () => {
  const x = ESTACIONES[0] + 120;
  const r = 38;

  it('sin carro debajo, el rodillo toca el piso', () => {
    expect(alturaCepillo(x, 0, r)).toBeCloseTo(-r);
  });

  it('sobre la cabina sube por encima del techo y nunca lo atraviesa', () => {
    const p = [...Array(1000).keys()].map((i) => i / 1000).find((q) => x - carroX(q) <= 290)!;
    const y = alturaCepillo(x, p, r);
    expect(y).toBeLessThanOrEqual(-180 - r + 1);
    for (let dx = -r; dx <= r; dx += 4) {
      const techo = techoDe(x - carroX(p) + dx);
      expect(y + Math.sqrt(r * r - dx * dx)).toBeLessThanOrEqual(techo + 0.01);
    }
  });
});
