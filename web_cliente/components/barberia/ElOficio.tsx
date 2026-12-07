'use client';

import { useEffect, useRef, useState } from 'react';
import { ScrollTrigger, useHidratado, useReducido } from '@/lib/movimiento';
import { montarOficio } from '@/lib/escena-oficio';
import { capituloDe } from '@/lib/oficio';
import { Maquina, Navaja } from './Herramientas';
import estilos from './ElOficio.module.css';

export const CAPITULOS = [
  { titulo: 'Marcamos la línea', texto: 'Todo empieza con el contorno: una línea limpia que enmarca la nuca.' },
  { titulo: 'Degradado a máquina', texto: 'El fade sube pasada a pasada, sin saltos, de la piel al largo que elijas.' },
  { titulo: 'Detalle a navaja', texto: 'La navaja cierra los bordes y define cada línea con precisión.' },
  { titulo: 'Tu estilo, listo', texto: 'Sales con el corte que pediste y la confianza de verte impecable.' },
] as const;


export function ElOficio() {
  const reducido = useReducido();
  const hidratado = useHidratado();
  const seccion = useRef<HTMLElement>(null);
  const escena = useRef<HTMLDivElement>(null);
  const lienzo = useRef<HTMLCanvasElement>(null);
  const maquina = useRef<HTMLDivElement>(null);
  const navaja = useRef<HTMLDivElement>(null);
  const relleno = useRef<HTMLSpanElement>(null);
  const [capitulo, setCapitulo] = useState(0);

  useEffect(() => {
    const el = seccion.current;
    const caja = escena.current;
    const cv = lienzo.current;
    if (!hidratado || !el || !caja || !cv) return;

    let capituloActual = -1;
    const oficio = montarOficio({
      caja,
      lienzo: cv,
      maquina: maquina.current,
      navaja: navaja.current,
      completo: reducido,
      alCambiar: (p) => {
        if (reducido) return;
        if (relleno.current) relleno.current.style.transform = `scaleX(${p})`;
        const cap = capituloDe(p);
        if (cap !== capituloActual) {
          capituloActual = cap;
          setCapitulo(cap);
        }
      },
    });

    const st = reducido
      ? null
      : ScrollTrigger.create({
          trigger: el,
          start: 'top top',
          end: 'bottom bottom',
          onUpdate: (self) => oficio.irA(self.progress),
        });

    return () => {
      st?.kill();
      oficio.destruir();
    };
  }, [reducido, hidratado]);

  if (reducido) {
    return (
      <section id="el-fade" className={estilos.estatica} aria-labelledby="t-fade">
        <h2 id="t-fade" className={estilos.tituloEstatico}>
          El fade, paso a paso
        </h2>
        <div className={estilos.estaticaCuerpo}>
          <div ref={escena} className={estilos.cuadroEstatico}>
            <canvas ref={lienzo} className={estilos.lienzo} aria-hidden="true" />
          </div>
          <ol className={estilos.lista}>
            {CAPITULOS.map((c, i) => (
              <li key={c.titulo}>
                <span className={estilos.numero}>{String(i + 1).padStart(2, '0')}</span>
                <h3>{c.titulo}</h3>
                <p>{c.texto}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>
    );
  }

  return (
    <section ref={seccion} id="el-fade" className={estilos.seccion} aria-labelledby="t-fade">
      <h2 id="t-fade" className={estilos.solo}>
        El fade, paso a paso
      </h2>
      <div ref={escena} className={estilos.escena}>
        <canvas ref={lienzo} className={estilos.lienzo} aria-hidden="true" />
        <div ref={maquina} className={estilos.herramienta} aria-hidden="true">
          <Maquina />
        </div>
        <div ref={navaja} className={estilos.herramienta} aria-hidden="true">
          <Navaja />
        </div>
        <div className={estilos.velo} aria-hidden="true" />
        <div className={estilos.capitulos}>
          {CAPITULOS.map((c, i) => (
            <article key={c.titulo} className={estilos.capitulo} data-activo={i === capitulo}>
              <span className={estilos.numero}>
                {String(i + 1).padStart(2, '0')} / {String(CAPITULOS.length).padStart(2, '0')}
              </span>
              <h3>{c.titulo}</h3>
              <p>{c.texto}</p>
            </article>
          ))}
        </div>
        <div className={estilos.barra} aria-hidden="true">
          <span ref={relleno} className={estilos.relleno} />
        </div>
      </div>
    </section>
  );
}
