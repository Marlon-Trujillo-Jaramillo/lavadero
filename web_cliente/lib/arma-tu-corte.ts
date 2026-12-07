import type { Servicio } from './negocio';

export type Fade = 'sin' | 'bajo' | 'medio' | 'alto';
export type Arriba = 'clasico' | 'texturizado';
export type Barba = 'sin' | 'perfilada' | 'completa';

export interface Opciones {
  fade: Fade;
  arriba: Arriba;
  barba: Barba;
  diseno: boolean;
  toalla: boolean;
}

export const OPCIONES_INICIALES: Opciones = {
  fade: 'sin',
  arriba: 'clasico',
  barba: 'sin',
  diseno: false,
  toalla: false,
};

/** Compara nombres sin mayúsculas, tildes, signos ni la palabra suelta "y". */
export function normalizar(nombre: string): string {
  return nombre
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .replace(/\bmas\b/g, ' ')
    .replace(/\by\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

const NOMBRES = {
  fade: 'Fade',
  clasico: 'Corte clásico',
  barba: 'Perfilado de barba',
  combo: 'Corte + barba',
  diseno: 'Diseño / líneas',
  toalla: 'Afeitado con toalla caliente',
} as const;

type Clave = keyof typeof NOMBRES;
type Catalogo = Partial<Record<Clave, Servicio>>;

export function catalogo(servicios: Servicio[]): Catalogo {
  const res: Catalogo = {};
  for (const clave of Object.keys(NOMBRES) as Clave[]) {
    const buscado = normalizar(NOMBRES[clave]);
    const s = servicios.find((x) => normalizar(x.nombre) === buscado);
    if (s) res[clave] = s;
  }
  return res;
}

/** Valores que el negocio puede ofrecer en cada grupo. Sin servicio, la opción no aparece. */
export function opcionesDisponibles(servicios: Servicio[]) {
  const c = catalogo(servicios);
  return {
    fade: [
      ...(c.clasico ? (['sin'] as const) : []),
      ...(c.fade ? (['bajo', 'medio', 'alto'] as const) : []),
    ] as Fade[],
    arriba: ['clasico', 'texturizado'] as Arriba[],
    barba: ['sin', ...(c.barba ? (['perfilada', 'completa'] as const) : [])] as Barba[],
    diseno: Boolean(c.diseno),
    toalla: Boolean(c.toalla),
  };
}

/** Servicios reales que cubren la selección. Fade + barba se reemplaza por "Corte + barba" si existe. */
export function serviciosDe(o: Opciones, servicios: Servicio[]): Servicio[] {
  const c = catalogo(servicios);
  const lista: Servicio[] = [];
  const corte = o.fade === 'sin' ? c.clasico : c.fade;
  const conBarba = o.barba !== 'sin' && c.barba;
  if (corte && conBarba && c.combo && corte === c.fade) lista.push(c.combo);
  else {
    if (corte) lista.push(corte);
    if (conBarba) lista.push(c.barba!);
  }
  if (o.diseno && c.diseno) lista.push(c.diseno);
  if (o.toalla && c.toalla) lista.push(c.toalla);
  return lista;
}

export function totales(lista: Servicio[]): { precio: number; duracionMinutos: number } {
  return {
    precio: lista.reduce((a, s) => a + s.precio, 0),
    duracionMinutos: lista.reduce((a, s) => a + s.duracionMinutos, 0),
  };
}

/** "Fade medio + barba perfilada": lo que se lee en el resumen y en el mensaje. */
export function descripcion(o: Opciones): string {
  const partes: string[] = [];
  partes.push(o.fade === 'sin' ? 'corte clásico' : `fade ${o.fade}`);
  if (o.arriba === 'texturizado') partes[0] += ' texturizado';
  if (o.barba !== 'sin') partes.push(`barba ${o.barba}`);
  if (o.diseno) partes.push('diseño');
  if (o.toalla) partes.push('toalla caliente');
  const texto = partes.join(' + ');
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}
