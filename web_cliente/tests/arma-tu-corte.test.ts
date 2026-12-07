import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import {
  OPCIONES_INICIALES,
  descripcion,
  normalizar,
  opcionesDisponibles,
  serviciosDe,
  totales,
  type Opciones,
} from '@/lib/arma-tu-corte';
import { parsearNegocio } from '@/lib/negocio';

const servicios = parsearNegocio(JSON.parse(readFileSync('fixtures/demo-barberia.json', 'utf8'))).servicios;
const con = (o: Partial<Opciones>): Opciones => ({ ...OPCIONES_INICIALES, ...o });
const nombres = (o: Opciones) => serviciosDe(o, servicios).map((s) => s.nombre);

describe('normalizar', () => {
  it('ignora mayúsculas, tildes y signos', () => {
    expect(normalizar('CORTE CLÁSICO')).toBe('corte clasico');
    expect(normalizar('Diseño / líneas')).toBe(normalizar('Diseño y líneas'));
  });
});

describe('serviciosDe', () => {
  it('sin fade es corte clásico', () => {
    expect(nombres(con({}))).toEqual(['Corte clásico']);
  });
  it('cualquier fade es el servicio Fade', () => {
    for (const fade of ['bajo', 'medio', 'alto'] as const) expect(nombres(con({ fade }))).toEqual(['Fade']);
  });
  it('fade más barba se reemplaza por Corte + barba', () => {
    expect(nombres(con({ fade: 'medio', barba: 'perfilada' }))).toEqual(['Corte + barba']);
  });
  it('sin fade más barba suma corte y perfilado', () => {
    expect(nombres(con({ barba: 'perfilada' }))).toEqual(['Corte clásico', 'Perfilado de barba']);
  });
  it('diseño se suma; la toalla no existe en el demo y se ignora', () => {
    expect(nombres(con({ diseno: true, toalla: true }))).toEqual(['Corte clásico', 'Diseño y líneas']);
  });
  it('sin Corte + barba en el catálogo suma Fade y Perfilado', () => {
    const sin = servicios.filter((s) => s.nombre !== 'Corte + barba');
    expect(serviciosDe(con({ fade: 'alto', barba: 'completa' }), sin).map((s) => s.nombre)).toEqual([
      'Fade',
      'Perfilado de barba',
    ]);
  });
});

describe('opcionesDisponibles', () => {
  it('oculta lo que el negocio no ofrece', () => {
    const d = opcionesDisponibles(servicios);
    expect(d.toalla).toBe(false);
    expect(d.diseno).toBe(true);
    expect(d.fade).toEqual(['sin', 'bajo', 'medio', 'alto']);
    const solo = servicios.filter((s) => s.nombre === 'Corte clásico');
    expect(opcionesDisponibles(solo)).toMatchObject({ fade: ['sin'], barba: ['sin'], diseno: false });
  });
});

describe('totales', () => {
  it('suma precio y duración', () => {
    const t = totales(serviciosDe(con({ fade: 'medio', barba: 'perfilada', diseno: true }), servicios));
    expect(t).toEqual({ precio: 55000, duracionMinutos: 70 });
  });
});

describe('descripcion', () => {
  it('arma el texto legible', () => {
    expect(descripcion(con({ fade: 'medio', barba: 'perfilada' }))).toBe('Fade medio + barba perfilada');
    expect(descripcion(con({}))).toBe('Corte clásico');
  });
});
