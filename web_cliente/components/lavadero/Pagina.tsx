import type { Negocio } from '@/lib/negocio';
import { Movimiento } from '@/components/barberia/Movimiento';
import { Servicios } from '@/components/barberia/Servicios';
import { Visitanos } from '@/components/barberia/Visitanos';
import estilos from '@/components/barberia/Pagina.module.css';
import { ElTunel } from './ElTunel';
import { Reserva } from './Reserva';

/** Web pública de un lavadero (spec 028, escena 3): el túnel abre la página. */
export function Pagina({ negocio }: { negocio: Negocio }) {
  return (
    <div className={estilos.pagina} data-vertical="LAVADERO" data-tema="lavadero">
      <Movimiento />
      <header className={estilos.barra}>
        <a className={estilos.marca} href="#inicio">
          {negocio.nombre}
        </a>
        <nav aria-label="Secciones" className={estilos.nav}>
          <a href="#servicios">Servicios</a>
          <a href="#reserva">Reserva</a>
          <a href="#visitanos">Visítanos</a>
        </nav>
      </header>
      <main id="inicio">
        <ElTunel nombre={negocio.nombre} titular="Entra con barro. Sale brillando." />
        <Servicios servicios={negocio.servicios} />
        <Reserva negocio={negocio} />
        <Visitanos negocio={negocio} />
      </main>
      <footer className={estilos.pie}>
        <p>{negocio.nombre} · Hecho con Lavadero</p>
      </footer>
    </div>
  );
}
