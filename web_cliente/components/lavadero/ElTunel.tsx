'use client';

import { useEffect, useRef, useState } from 'react';
import { montarTunel } from '@/lib/escena-tunel';
import { ScrollTrigger, useHidratado, useReducido } from '@/lib/movimiento';
import { capituloDe } from '@/lib/tunel';
import estilos from './ElTunel.module.css';

export const CAPITULOS = [
  { titulo: 'Espuma activa', texto: 'La espuma afloja el barro y el polvo sin rayar la pintura.' },
  { titulo: 'Enjuague a presión', texto: 'El agua se lleva la espuma y la mugre, de arriba abajo.' },
  { titulo: 'Secado con microfibra', texto: 'Tiras suaves que secan sin dejar marcas de agua.' },
  { titulo: 'Brillo final', texto: 'Tu carro sale limpio, seco y brillante, listo para la calle.' },
] as const;

/**
 * Entrada de la web del lavadero (spec 028, escena 3): el carro cruza el túnel con el scroll.
 * Con reduced motion, el carro limpio y quieto y los cuatro pasos en lista.
 */
export function ElTunel({ nombre, titular }: { nombre: string; titular: string }) {
  const reducido = useReducido();
  const hidratado = useHidratado();
  const seccion = useRef<HTMLElement>(null);
  const escena = useRef<HTMLDivElement>(null);
  const lienzo = useRef<HTMLCanvasElement>(null);
  const relleno = useRef<HTMLSpanElement>(null);
  const [capitulo, setCapitulo] = useState(0);

  useEffect(() => {
    const el = seccion.current;
    const caja = escena.current;
    const cv = lienzo.current;
    if (!hidratado || !el || !caja || !cv) return;

    let actual = -1;
    const tunel = montarTunel({
      caja,
      lienzo: cv,
      rotulo: nombre,
      progresoInicial: reducido ? 1 : 0,
      alCambiar: (p) => {
        if (reducido) return;
        if (relleno.current) relleno.current.style.transform = `scaleX(${p})`;
        const cap = capituloDe(p);
        if (cap !== actual) {
          actual = cap;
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
          onUpdate: (self) => tunel.irA(self.progress),
        });
    return () => {
      st?.kill();
      tunel.destruir();
    };
  }, [reducido, hidratado, nombre]);

  return (
    <section ref={seccion} className={estilos.seccion} data-reducido={reducido} aria-labelledby="titular">
      <div ref={escena} className={estilos.escena}>
        <canvas ref={lienzo} className={estilos.lienzo} aria-hidden="true" />
        <div className={estilos.velo} aria-hidden="true" />
        <div className={estilos.texto}>
          <p className={estilos.etiqueta}>{nombre}</p>
          <h1 id="titular" className={estilos.titular}>
            {titular}
          </h1>
          <ol className={estilos.capitulos}>
            {CAPITULOS.map((c, i) => (
              <li key={c.titulo} className={estilos.capitulo} data-activo={reducido || i === capitulo}>
                <span className={estilos.numero}>
                  {String(i + 1).padStart(2, '0')} / {String(CAPITULOS.length).padStart(2, '0')}
                </span>
                <h2>{c.titulo}</h2>
                <p>{c.texto}</p>
              </li>
            ))}
          </ol>
          <a className={estilos.boton} href="#reserva">
            Reservar mi lavado
          </a>
        </div>
        <div className={estilos.barra} aria-hidden="true">
          <span ref={relleno} className={estilos.relleno} />
        </div>
      </div>
    </section>
  );
}
