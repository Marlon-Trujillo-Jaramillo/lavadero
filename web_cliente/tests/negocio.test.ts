import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { formatoCOP } from '@/lib/formato';
import { parsearNegocio } from '@/lib/negocio';

const fixture = (n: string): unknown => JSON.parse(readFileSync(`fixtures/${n}.json`, 'utf8'));

describe('parsearNegocio', () => {
  it('acepta los fixtures', () => {
    const b = parsearNegocio(fixture('demo-barberia'));
    expect(b.nombre).toBe('Navaja Barber Studio');
    expect(b.servicios).toHaveLength(6);
    expect(parsearNegocio(fixture('demo')).vertical).toBe('LAVADERO');
  });

  it('rechaza datos incompletos', () => {
    const sinNombre = { ...(fixture('demo') as Record<string, unknown>), nombre: '' };
    expect(() => parsearNegocio(sinNombre)).toThrow(/nombre/);
    expect(() => parsearNegocio({ ...(fixture('demo') as object), servicios: [{ id: 'x' }] })).toThrow(/servicios\[0\]/);
    expect(() => parsearNegocio({ ...(fixture('demo') as object), vertical: 'OTRA' })).toThrow(/vertical/);
    expect(() => parsearNegocio(null)).toThrow();
  });
});

describe('formatoCOP', () => {
  it('formatea pesos sin decimales', () => {
    const t = formatoCOP(30000).replace(/\s/g, ' ');
    expect(t).toMatch(/\$\s?30\.000/);
    expect(t).not.toMatch(/,00/);
  });
});
