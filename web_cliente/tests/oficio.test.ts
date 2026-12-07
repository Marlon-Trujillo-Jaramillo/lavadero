import { describe, expect, it } from 'vitest';
import {
  FASES,
  capituloDe,
  crearCabellos,
  largoDe,
  lineaNuca,
  poseMaquina,
  tramo,
} from '@/lib/oficio';

describe('oficio: fases y capítulos', () => {
  it('tramo normaliza dentro del intervalo y satura fuera', () => {
    expect(tramo(0.1, 0.2, 0.4)).toBe(0);
    expect(tramo(0.3, 0.2, 0.4)).toBeCloseTo(0.5);
    expect(tramo(0.9, 0.2, 0.4)).toBe(1);
  });

  it('el capítulo sigue los límites de las fases', () => {
    expect(capituloDe(0)).toBe(0);
    expect(capituloDe(FASES.linea[1] + 0.001)).toBe(1);
    expect(capituloDe(FASES.maquina[1] + 0.001)).toBe(2);
    expect(capituloDe(FASES.navaja[1] + 0.001)).toBe(3);
    expect(capituloDe(1)).toBe(3);
  });
});

describe('oficio: la nuca', () => {
  it('la línea de la nuca es más baja en el centro que a los lados', () => {
    expect(lineaNuca(500)).toBeGreaterThan(lineaNuca(260));
    expect(lineaNuca(500)).toBeGreaterThan(lineaNuca(740));
  });

  it('los cabellos son deterministas', () => {
    const a = crearCabellos();
    const b = crearCabellos();
    expect(a.length).toBeGreaterThan(1500);
    expect(a[42]).toEqual(b[42]);
  });
});

describe('oficio: el corte', () => {
  const cabellos = crearCabellos();
  const bajo = cabellos.find((c) => c.h > 5 && c.h < 40)!;
  const alto = cabellos.find((c) => c.h > 420)!;

  it('antes de la máquina el pelo está largo', () => {
    expect(largoDe(bajo, 0)).toBeCloseTo(bajo.largo);
  });

  it('después de la máquina queda el degradado: corto abajo, largo arriba', () => {
    const fin = FASES.maquina[1];
    expect(largoDe(bajo, fin)).toBeLessThan(bajo.largo * 0.3);
    expect(largoDe(alto, fin)).toBeCloseTo(alto.largo);
  });

  it('el corte se deshace al volver hacia arriba (todo depende del scroll)', () => {
    const medio = (FASES.maquina[0] + FASES.maquina[1]) / 2;
    const ida = cabellos.map((c) => largoDe(c, medio));
    largoDe(bajo, 1);
    expect(cabellos.map((c) => largoDe(c, medio))).toEqual(ida);
  });
});

describe('oficio: la máquina', () => {
  it('entra desde abajo y sale al terminar su fase', () => {
    expect(poseMaquina(0).visible).toBe(false);
    expect(poseMaquina((FASES.maquina[0] + FASES.maquina[1]) / 2).visible).toBe(true);
    expect(poseMaquina(FASES.navaja[1]).visible).toBe(false);
  });

  it('sube durante cada pasada', () => {
    const [a, b] = FASES.maquina;
    const paso = (b - a) / 5;
    const inicio = poseMaquina(a + paso * 0.1);
    const arriba = poseMaquina(a + paso * 0.6);
    expect(arriba.y).toBeLessThan(inicio.y);
  });
});
