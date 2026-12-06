import Link from 'next/link';
import { cargarNegocio, slugsNegocios } from '@/lib/negocio';
import estilos from './inicio.module.css';

export default async function Inicio() {
  const negocios = await Promise.all(slugsNegocios().map(cargarNegocio));
  return (
    <main className={estilos.pagina} data-vertical="LAVADERO">
      <h1>Negocios</h1>
      <ul className={estilos.lista}>
        {negocios.map((n) => (
          <li key={n.slug}>
            <Link href={`/${n.slug}/`}>{n.nombre}</Link>
          </li>
        ))}
      </ul>
    </main>
  );
}
