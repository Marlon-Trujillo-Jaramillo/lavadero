const ZONA = 'America/Bogota';

/** Hoy y los 6 días siguientes como yyyy-MM-dd en hora de Bogotá. */
export function proximosDias(ahora: Date, cuantos = 7): string[] {
  const f = new Intl.DateTimeFormat('en-CA', { timeZone: ZONA, year: 'numeric', month: '2-digit', day: '2-digit' });
  const hoy = f.format(ahora); // yyyy-MM-dd
  const [a, m, d] = hoy.split('-').map(Number) as [number, number, number];
  return Array.from({ length: cuantos }, (_, i) => {
    const dia = new Date(Date.UTC(a, m - 1, d + i));
    return dia.toISOString().slice(0, 10);
  });
}

/** Mediodía de Bogotá de ese día, para formatear el chip sin saltos de zona. */
export const instanteDelDia = (fecha: string): Date => new Date(`${fecha}T12:00:00-05:00`);

const BASE = process.env.NEXT_PUBLIC_API_BASE_URL ?? '';

export async function pedirHorarios(slug: string, servicioId: string, fecha: string): Promise<Date[]> {
  if (process.env.NEXT_PUBLIC_HORARIOS_FIXTURE === '1') {
    const { default: fixture } = await import('@/fixtures/horarios.json');
    return fixture.horas.map((h) => new Date(`${fecha}T${h}:00-05:00`));
  }
  const url =
    `${BASE}/api/v1/publico/negocios/${encodeURIComponent(slug)}/horarios-libres` +
    `?servicioId=${encodeURIComponent(servicioId)}&fecha=${fecha}`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`horarios ${res.status}`);
  const datos: unknown = await res.json();
  if (!Array.isArray(datos)) throw new Error('horarios: respuesta inesperada');
  return datos.map((x) => new Date(String(x))).filter((d) => !Number.isNaN(d.getTime()));
}
