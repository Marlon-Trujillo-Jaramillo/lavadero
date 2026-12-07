import type { Negocio } from '@/lib/negocio';
import { ArmaTuCorte } from './ArmaTuCorte';
import { Entrada } from './Entrada';
import { Movimiento } from './Movimiento';
import { SecuenciaFade } from './SecuenciaFade';
import { Servicios } from './Servicios';
import { Visitanos } from './Visitanos';
import estilos from './Pagina.module.css';

export function Pagina({ negocio }: { negocio: Negocio }) {
  return (
    <div className={estilos.pagina} data-vertical="BARBERIA" data-tema="navaja">
      <Movimiento />
      <header className={estilos.barra}>
        <a className={estilos.marca} href="#inicio">
          {negocio.nombre}
        </a>
        <nav aria-label="Secciones" className={estilos.nav}>
          <a href="#servicios">Servicios</a>
          <a href="#arma-tu-corte">Arma tu corte</a>
          <a href="#visitanos">Visítanos</a>
        </nav>
      </header>
      <main id="inicio">
        <Entrada
          nombre={negocio.nombre}
          titular="El arte del corte, a navaja"
          bajada="Fade, barba y detalle con el pulso de un oficio que no se apura. Mira cómo se hace y arma el tuyo."
        />
        <SecuenciaFade />
        <Servicios servicios={negocio.servicios} />
        <ArmaTuCorte negocio={negocio} />
        <Visitanos negocio={negocio} />
      </main>
      <footer className={estilos.pie}>
        <p>{negocio.nombre} · Hecho con Lavadero</p>
      </footer>
    </div>
  );
}
