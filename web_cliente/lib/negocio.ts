import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

export type Vertical = 'BARBERIA' | 'LAVADERO';

export interface Servicio {
  id: string;
  nombre: string;
  descripcion: string;
  duracionMinutos: number;
  precio: number;
  moneda: string;
}

export interface Sucursal {
  nombre: string;
  /** Null si el negocio no la ha registrado. */
  direccion: string | null;
}

export interface Negocio {
  slug: string;
  nombre: string;
  vertical: Vertical;
  apertura: string;
  cierre: string;
  servicios: Servicio[];
  sucursales: Sucursal[];
}

type Obj = Record<string, unknown>;

function objeto(v: unknown, donde: string): Obj {
  if (typeof v !== 'object' || v === null || Array.isArray(v)) {
    throw new Error(`Negocio inválido: ${donde} no es un objeto`);
  }
  return v as Obj;
}

function texto(o: Obj, campo: string, donde: string): string {
  const v = o[campo];
  if (typeof v !== 'string' || v.trim() === '') {
    throw new Error(`Negocio inválido: falta ${donde}.${campo}`);
  }
  return v;
}

function numero(o: Obj, campo: string, donde: string): number {
  const v = o[campo];
  if (typeof v !== 'number' || !Number.isFinite(v)) {
    throw new Error(`Negocio inválido: falta ${donde}.${campo}`);
  }
  return v;
}

function lista(o: Obj, campo: string): unknown[] {
  const v = o[campo];
  if (!Array.isArray(v)) throw new Error(`Negocio inválido: ${campo} no es una lista`);
  return v;
}

/** Valida la forma mínima de la respuesta del backend y la devuelve tipada. */
export function parsearNegocio(json: unknown): Negocio {
  const o = objeto(json, 'negocio');
  const vertical = texto(o, 'vertical', 'negocio');
  if (vertical !== 'BARBERIA' && vertical !== 'LAVADERO') {
    throw new Error(`Negocio inválido: vertical desconocida (${vertical})`);
  }
  return {
    slug: texto(o, 'slug', 'negocio'),
    nombre: texto(o, 'nombre', 'negocio'),
    vertical,
    apertura: texto(o, 'apertura', 'negocio'),
    cierre: texto(o, 'cierre', 'negocio'),
    servicios: lista(o, 'servicios').map((s, i) => {
      const d = `servicios[${i}]`;
      const so = objeto(s, d);
      return {
        id: texto(so, 'id', d),
        nombre: texto(so, 'nombre', d),
        descripcion: typeof so.descripcion === 'string' ? so.descripcion : '',
        duracionMinutos: numero(so, 'duracionMinutos', d),
        precio: numero(so, 'precio', d),
        moneda: texto(so, 'moneda', d),
      };
    }),
    sucursales: lista(o, 'sucursales').map((s, i) => {
      const d = `sucursales[${i}]`;
      const so = objeto(s, d);
      const direccion = typeof so.direccion === 'string' && so.direccion.trim() !== '' ? so.direccion : null;
      return { nombre: texto(so, 'nombre', d), direccion };
    }),
  };
}

/** Slugs a generar: variable NEGOCIOS (coma) o los de demostración. */
export function slugsNegocios(): string[] {
  const crudo = process.env.NEGOCIOS ?? 'demo-barberia,demo';
  return crudo.split(',').map((s) => s.trim()).filter(Boolean);
}

/** Lee el negocio del backend o, con NEGOCIO_FIXTURES=1, de fixtures/<slug>.json. */
export async function cargarNegocio(slug: string): Promise<Negocio> {
  if (process.env.NEGOCIO_FIXTURES === '1') {
    const ruta = join(process.cwd(), 'fixtures', `${slug}.json`);
    return parsearNegocio(JSON.parse(await readFile(ruta, 'utf8')));
  }
  const base = process.env.API_BASE_URL ?? 'http://localhost:8080';
  const url = `${base}/api/v1/publico/negocios/${encodeURIComponent(slug)}`;
  let res: Response;
  try {
    res = await fetch(url);
  } catch (e) {
    throw new Error(
      `No se pudo consultar ${url}: ${(e as Error).message}. ` +
        'Levanta el backend o usa NEGOCIO_FIXTURES=1. No se publica una página vacía.',
    );
  }
  if (!res.ok) {
    throw new Error(`El backend respondió ${res.status} para el negocio "${slug}" (${url}).`);
  }
  return parsearNegocio(await res.json());
}

/**
 * Negocios con página: barberías y lavaderos (spec 028, escena 3). Generar la página no la
 * publica: el deploy copia solo la carpeta del negocio que se decide publicar.
 */
export async function cargarNegocios(): Promise<Negocio[]> {
  return Promise.all(slugsNegocios().map(cargarNegocio));
}
