import Link from 'next/link';
import { cargarNegociosBarberia } from '@/lib/negocio';
import { slugify } from '@/lib/slug';
import estilos from './inicio.module.css';

export default async function Inicio() {
  const negocios = await cargarNegociosBarberia();
  return (
    <main className={estilos.pagina} data-vertical="BARBERIA" data-tema="navaja">
      <h1>Negocios</h1>
      <ul className={estilos.lista}>
        {negocios.map((n) => (
          <li key={n.slug}>
            <Link href={`/${slugify(n.nombre)}/`}>{n.nombre}</Link>
          </li>
        ))}
      </ul>
    </main>
  );
}
