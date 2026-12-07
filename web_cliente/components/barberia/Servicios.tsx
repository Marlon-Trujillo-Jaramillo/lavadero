import { formatoCOP, formatoDuracion } from '@/lib/formato';
import type { Servicio } from '@/lib/negocio';
import estilos from './Servicios.module.css';

export function Servicios({ servicios }: { servicios: Servicio[] }) {
  return (
    <section id="servicios" className={estilos.seccion} aria-labelledby="t-servicios">
      <div className={estilos.contenedor}>
        <header className={estilos.cabecera} data-revelar>
          <p className={estilos.etiqueta}>La carta</p>
          <h2 id="t-servicios">Servicios</h2>
        </header>
        <div className={estilos.rejilla}>
          {servicios.map((s, i) => (
            <article key={s.id} className={estilos.tarjeta} data-revelar>
              <span className={estilos.indice} aria-hidden="true">
                {String(i + 1).padStart(2, '0')}
              </span>
              <h3>{s.nombre}</h3>
              {s.descripcion && <p className={estilos.descripcion}>{s.descripcion}</p>}
              <dl className={estilos.datos}>
                <div>
                  <dt>Duración</dt>
                  <dd>{formatoDuracion(s.duracionMinutos)}</dd>
                </div>
                <div>
                  <dt>Precio</dt>
                  <dd className={estilos.precio}>{formatoCOP(s.precio)}</dd>
                </div>
              </dl>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
