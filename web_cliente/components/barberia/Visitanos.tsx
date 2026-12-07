import { urlMapa } from '@/lib/formato';
import type { Negocio } from '@/lib/negocio';
import estilos from './Visitanos.module.css';

export function Visitanos({ negocio }: { negocio: Negocio }) {
  const principal = negocio.sucursales[0];
  return (
    <section id="visitanos" className={estilos.seccion} aria-labelledby="t-visita">
      <div className={estilos.contenedor}>
        <header className={estilos.cabecera} data-revelar>
          <p className={estilos.etiqueta}>Te esperamos</p>
          <h2 id="t-visita">Visítanos</h2>
        </header>
        <div className={estilos.rejilla}>
          <div className={estilos.datos} data-revelar>
            <div>
              <h3>Horario</h3>
              <p>
                Todos los días, {negocio.apertura} – {negocio.cierre}
              </p>
            </div>
            {negocio.sucursales.map((s) => (
              <div key={s.nombre}>
                <h3>{s.nombre}</h3>
                {s.direccion && (
                  <>
                    <p>{s.direccion}</p>
                    <a className={estilos.enlace} href={urlMapa(s.direccion)} target="_blank" rel="noopener noreferrer">
                      Cómo llegar
                    </a>
                  </>
                )}
              </div>
            ))}
          </div>
          {principal?.direccion && (
            <div className={estilos.mapa} data-revelar>
              <iframe
                title={`Mapa de ${principal.nombre}`}
                src={`https://www.google.com/maps?q=${encodeURIComponent(principal.direccion)}&output=embed`}
                loading="lazy"
                referrerPolicy="no-referrer"
              />
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
