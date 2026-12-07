'use client';

import { Fragment, useEffect, useRef, useState } from 'react';
import { gsap, useHidratado, useReducido } from '@/lib/movimiento';
import { ruta } from '@/lib/formato';
import estilos from './Entrada.module.css';

interface Props {
  nombre: string;
  titular: string;
  bajada: string;
}

export function Entrada({ nombre, titular, bajada }: Props) {
  const reducido = useReducido();
  const hidratado = useHidratado();
  const [reproduciendo, setReproduciendo] = useState(false);
  const seccion = useRef<HTMLElement>(null);
  const medio = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (reducido || !seccion.current) return;
    const ctx = gsap.context(() => {
      gsap
        .timeline({ defaults: { ease: 'power4.out' } })
        .from('[data-palabra]', { yPercent: 115, duration: 1.3, stagger: 0.09, delay: 0.25 })
        .from('[data-aparece]', { y: 22, opacity: 0, duration: 1, stagger: 0.14 }, '-=0.8');
      gsap.to(medio.current, {
        scale: 1.14,
        yPercent: 6,
        ease: 'none',
        scrollTrigger: { trigger: seccion.current, start: 'top top', end: 'bottom top', scrub: true },
      });
    }, seccion);
    return () => ctx.revert();
  }, [reducido]);

  return (
    <section ref={seccion} className={estilos.entrada} aria-labelledby="titular">
      <div ref={medio} className={estilos.medio} aria-hidden="true">
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src={ruta('/medios/barberia/hero.jpg')} alt="" width={1280} height={720} className={estilos.poster} />
        {hidratado && !reducido && (
          <video
            className={estilos.video}
            data-listo={reproduciendo}
            src={ruta('/medios/barberia/hero.mp4')}
            poster={ruta('/medios/barberia/hero.jpg')}
            autoPlay
            muted
            loop
            playsInline
            preload="auto"
            onPlaying={() => setReproduciendo(true)}
          />
        )}
      </div>
      <div className={estilos.velo} aria-hidden="true" />

      <div className={estilos.contenido}>
        <p className={estilos.etiqueta} data-aparece>
          {nombre}
        </p>
        <h1 id="titular" className={estilos.titular}>
          {titular.split(' ').map((p, i) => (
            <Fragment key={i}>
              {i > 0 && ' '}
              <span className={estilos.mascara}>
                <span data-palabra className={estilos.palabra}>
                  {p}
                </span>
              </span>
            </Fragment>
          ))}
        </h1>
        <p className={estilos.bajada} data-aparece>
          {bajada}
        </p>
        <a className={estilos.cta} href="#arma-tu-corte" data-aparece>
          Arma tu corte
        </a>
      </div>
      <span className={estilos.indicador} aria-hidden="true" />
    </section>
  );
}
