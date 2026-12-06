import type { Metadata } from 'next';
import { Landing } from '@/components/Landing';
import { cargarNegocio, slugsNegocios } from '@/lib/negocio';

export const dynamicParams = false;

export const generateStaticParams = () => slugsNegocios().map((slug) => ({ slug }));

export async function generateMetadata({
  params,
}: {
  params: Promise<{ slug: string }>;
}): Promise<Metadata> {
  const n = await cargarNegocio((await params).slug);
  const description = `${n.nombre}: ${n.servicios.map((s) => s.nombre).join(', ')}.`;
  return {
    title: n.nombre,
    description,
    openGraph: { title: n.nombre, description, type: 'website', locale: 'es_CO' },
  };
}

export default async function Pagina({ params }: { params: Promise<{ slug: string }> }) {
  return <Landing negocio={await cargarNegocio((await params).slug)} />;
}
