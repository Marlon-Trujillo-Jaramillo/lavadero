import type { Metadata } from 'next';
import { Pagina as PaginaBarberia } from '@/components/barberia/Pagina';
import { cargarNegociosBarberia, type Negocio } from '@/lib/negocio';
import { slugify } from '@/lib/slug';

export const dynamicParams = false;

export const generateStaticParams = async () =>
  (await cargarNegociosBarberia()).map((n) => ({ slug: slugify(n.nombre) }));

async function negocioDe(ruta: string): Promise<Negocio> {
  const n = (await cargarNegociosBarberia()).find((x) => slugify(x.nombre) === ruta);
  if (!n) throw new Error(`No hay negocio de barbería para la ruta "${ruta}"`);
  return n;
}

export async function generateMetadata({
  params,
}: {
  params: Promise<{ slug: string }>;
}): Promise<Metadata> {
  const n = await negocioDe((await params).slug);
  const description = `${n.nombre}: ${n.servicios.map((s) => s.nombre).join(', ')}. Arma tu corte y reserva.`;
  return {
    title: n.nombre,
    description,
    openGraph: { title: n.nombre, description, type: 'website', locale: 'es_CO' },
  };
}

export default async function Pagina({ params }: { params: Promise<{ slug: string }> }) {
  return <PaginaBarberia negocio={await negocioDe((await params).slug)} />;
}
