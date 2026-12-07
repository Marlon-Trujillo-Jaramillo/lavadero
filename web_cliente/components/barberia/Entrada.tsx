'use client';

import { Fragment, useEffect, useRef } from 'react';
import { gsap, useReducido } from '@/lib/movimiento';
import { APERTURA_TIJERAS, Tijeras } from './Herramientas';
import estilos from './Entrada.module.css';

interface Props {
  nombre: string;
  titular: string;
  bajada: string;
}

/**
 * Entrada (spec 027): titular a la izquierda y unas tijeras ilustradas a la derecha.
 * Al bajar, las tijeras giran, se cierran y cortan el hilo dorado. Nada se mueve sin scroll,
 * salvo la entrada inicial del texto y las tijeras.
 */
export function Entrada({ nombre, titular, bajada }: Props) {
  const reducido = useReducido();
  const seccion = useRef<HTMLElement>(null);

  useEffect(() => {
    const el = seccion.current;
    if (reducido || !el) return;
    const ctx = gsap.context(() => {
      gsap
        .timeline({ defaults: { ease: 'power4.out' } })
        .from('[data-palabra]', { yPercent: 115, duration: 1.4, stagger: 0.09, delay: 0.2 })
        .from('[data-aparece]', { y: 22, opacity: 0, duration: 1.1, stagger: 0.14 }, '-=0.9')
        .from('[data-tijeras-entrada]', { opacity: 0, x: 60, rotation: -8, scale: 0.94, duration: 2, ease: 'power3.out' }, 0.1)
        .from('[data-hilo-arriba], [data-hilo-abajo]', { opacity: 0, duration: 1.6, ease: 'power2.out' }, 0.8);

      const origen = { svgOrigin: '300 180' };
      gsap.set('[data-hoja="a"]', { rotation: -APERTURA_TIJERAS, ...origen });
      gsap.set('[data-hoja="b"]', { rotation: APERTURA_TIJERAS, ...origen });

      gsap
        .timeline({
          defaults: { ease: 'none' },
          // scrub con inercia: el movimiento persigue al scroll con suavidad, nunca salta.
          scrollTrigger: { trigger: el, start: 'top top', end: 'bottom top', scrub: 1.4, invalidateOnRefresh: true },
        })
        .to('[data-hoja="a"]', { rotation: -0.6, duration: 0.3, ease: 'power2.in', ...origen }, 0)
        .to('[data-hoja="b"]', { rotation: 0.6, duration: 0.3, ease: 'power2.in', ...origen }, 0)
        .fromTo('[data-chispa]', { opacity: 0, scale: 0.2, svgOrigin: '486 180' }, { opacity: 0.9, scale: 1, duration: 0.03 }, 0.28)
        .to('[data-chispa]', { opacity: 0, scale: 2.6, duration: 0.12, ease: 'power2.out' }, 0.31)
        .to('[data-hilo-arriba]', { y: -90, rotation: -16, opacity: 0, svgOrigin: '486 180', duration: 0.4, ease: 'power1.in' }, 0.3)
        .to('[data-hilo-abajo]', { y: 170, rotation: 14, opacity: 0, svgOrigin: '486 180', duration: 0.48, ease: 'power2.in' }, 0.3)
        // Parallax: las tijeras bajan a media velocidad del scroll, así se ve el corte completo.
        .to('[data-tijeras-scroll]', { rotation: '+=10', y: () => window.innerHeight * 0.55, xPercent: -6, scale: 0.92, duration: 1 }, 0)
        .to('[data-foco]', { opacity: 0.35, scale: 1.2, duration: 1 }, 0)
        .to('[data-contenido]', { yPercent: -10, opacity: 0.25, duration: 1 }, 0.2);
    }, el);
    return () => ctx.revert();
  }, [reducido]);

  return (
    <section ref={seccion} className={estilos.entrada} aria-labelledby="titular">
      <div className={estilos.foco} data-foco aria-hidden="true" />
      <div className={estilos.grano} aria-hidden="true" />

      <div className={estilos.herramienta} data-tijeras-scroll aria-hidden="true">
        <div data-tijeras-entrada>
          <Tijeras className={estilos.tijeras} />
        </div>
      </div>
      <div className={estilos.velo} aria-hidden="true" />

      <div className={estilos.contenido} data-contenido>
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
