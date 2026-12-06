import { contenidoDe, fotoDe } from '@/lib/contenido';
import { ruta, urlMapa } from '@/lib/formato';
import type { Negocio } from '@/lib/negocio';
import estilos from './Landing.module.css';
import { TarjetaServicio } from './TarjetaServicio';

export function Landing({ negocio }: { negocio: Negocio }) {
  const c = contenidoDe(negocio.vertical);
  return (
    <div className={estilos.pagina} data-vertical={negocio.vertical}>
      <main>
        <section className={estilos.heroe}>
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src={ruta(fotoDe(c, 'heroe'))} alt="" width={1600} height={1000} className={estilos.heroeFoto} />
          <div className={estilos.heroeVelo} />
          <div className={estilos.heroeTexto}>
            <p className={estilos.etiqueta}>{negocio.nombre}</p>
            <h1>{c.titular}</h1>
            <a className={estilos.cta} href="#servicios">
              Ver servicios
            </a>
          </div>
        </section>

        <section id="servicios" className={estilos.seccion} aria-labelledby="t-servicios">
          <h2 id="t-servicios">Servicios</h2>
          <div className={estilos.grilla}>
            {negocio.servicios.map((s, i) => (
              <TarjetaServicio
                key={s.id}
                servicio={s}
                foto={fotoDe(c, c.fotosServicio[i % c.fotosServicio.length] ?? 'heroe')}
              />
            ))}
          </div>
        </section>

        <section className={estilos.ritual} aria-labelledby="t-ritual">
          <div className={estilos.seccion}>
            <h2 id="t-ritual">{c.tituloEscena}</h2>
          </div>
          <div className={estilos.ritualEscena}>
            <div className={estilos.ritualMarco}>
              {c.escena.map((e, i) => (
                <figure key={e.archivo} className={estilos.cuadro} style={{ '--i': i } as React.CSSProperties}>
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img src={ruta(fotoDe(c, e.archivo))} alt="" width={1000} height={700} loading="lazy" />
                  <figcaption>
                    <span className={estilos.cuadroNumero}>
                      {String(i + 1).padStart(2, '0')} / {String(c.escena.length).padStart(2, '0')}
                    </span>
                    <strong className={estilos.cuadroTitulo}>{e.titulo}</strong>
                    <span className={estilos.cuadroTexto}>{e.texto}</span>
                  </figcaption>
                </figure>
              ))}
            </div>
          </div>
        </section>

        <section className={estilos.seccion} aria-labelledby="t-visita">
          <h2 id="t-visita">Visítanos</h2>
          <div className={estilos.visita}>
            <div className={estilos.tarjetaCuerpo}>
              <h3>Horario</h3>
              <p>
                Todos los días, {negocio.apertura} – {negocio.cierre}
              </p>
            </div>
            {negocio.sucursales.map((s) => (
              <div key={s.nombre} className={estilos.tarjetaCuerpo}>
                <h3>{s.nombre}</h3>
                {s.direccion && (
                  <>
                    <p className={estilos.secundario}>{s.direccion}</p>
                    <a className={estilos.enlace} href={urlMapa(s.direccion)} target="_blank" rel="noopener noreferrer">
                      Cómo llegar
                    </a>
                  </>
                )}
              </div>
            ))}
          </div>
        </section>
      </main>
      <footer className={estilos.pie}>
        <p>
          {negocio.nombre} · Hecho con Lavadero
        </p>
      </footer>
    </div>
  );
}
