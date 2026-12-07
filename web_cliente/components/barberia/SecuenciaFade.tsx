'use client';

import { useEffect, useRef, useState } from 'react';
import { ruta } from '@/lib/formato';
import { ScrollTrigger, useReducido } from '@/lib/movimiento';
import estilos from './SecuenciaFade.module.css';

const CUADROS = 90;

export const CAPITULOS = [
  { titulo: 'Marcamos la línea', texto: 'Todo empieza con el contorno: una línea limpia que enmarca el rostro.', cuadro: 1 },
  { titulo: 'Degradado a máquina', texto: 'El fade sube capa por capa, sin saltos, de la piel al largo que elijas.', cuadro: 30 },
  { titulo: 'Detalle a navaja', texto: 'La navaja cierra los bordes y define cada línea con precisión.', cuadro: 60 },
  { titulo: 'Tu estilo, listo', texto: 'Sales con el corte que pediste y la confianza de verte impecable.', cuadro: 90 },
] as const;

const cuadroUrl = (carpeta: 720 | 1280, n: number) =>
  ruta(`/medios/barberia/fade/${carpeta}/${String(n).padStart(3, '0')}.webp`);

export function SecuenciaFade() {
  const reducido = useReducido();
  const seccion = useRef<HTMLElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const relleno = useRef<HTMLSpanElement>(null);
  const [capitulo, setCapitulo] = useState(0);

  useEffect(() => {
    const el = seccion.current;
    const lienzo = canvas.current;
    const ctx = lienzo?.getContext('2d');
    if (reducido || !el || !lienzo || !ctx) return;

    const carpeta = window.innerWidth < 900 ? 720 : 1280;
    const cuadros: (HTMLImageElement | undefined)[] = new Array(CUADROS);
    let objetivo = 0;
    let dibujado = -1;
    let pendiente = false;
    let cargando = false;

    const dibujar = () => {
      pendiente = false;
      // Cuadro exacto si ya llegó; si no, el más cercano ya cargado (primero hacia atrás).
      let i = objetivo;
      while (i >= 0 && !cuadros[i]) i--;
      if (i < 0) for (i = objetivo; i < CUADROS && !cuadros[i]; i++);
      const img = cuadros[i];
      if (!img || i === dibujado) return;
      if (lienzo.width !== img.naturalWidth) {
        lienzo.width = img.naturalWidth;
        lienzo.height = img.naturalHeight;
      }
      ctx.drawImage(img, 0, 0);
      dibujado = i;
    };
    const pedir = () => {
      if (pendiente) return;
      pendiente = true;
      requestAnimationFrame(dibujar);
    };

    const cargar = async () => {
      if (cargando) return;
      cargando = true;
      const orden = Array.from({ length: CUADROS }, (_, i) => i);
      let siguiente = 0;
      const trabajador = async () => {
        while (siguiente < orden.length) {
          const i = orden[siguiente++]!;
          await new Promise<void>((resolver) => {
            const img = new Image();
            img.onload = () => {
              cuadros[i] = img;
              if (i === objetivo || dibujado < 0) pedir();
              resolver();
            };
            img.onerror = () => resolver();
            img.src = cuadroUrl(carpeta, i + 1);
          });
        }
      };
      await Promise.all([trabajador(), trabajador(), trabajador(), trabajador()]);
    };

    const vigia = new IntersectionObserver(
      (e) => {
        if (e.some((x) => x.isIntersecting)) {
          void cargar();
          vigia.disconnect();
        }
      },
      { rootMargin: '1500px 0px' },
    );
    vigia.observe(el);

    let actual = 0;
    const st = ScrollTrigger.create({
      trigger: el,
      start: 'top top',
      end: 'bottom bottom',
      onUpdate: (self) => {
        const p = self.progress;
        const n = Math.min(CUADROS - 1, Math.round(p * (CUADROS - 1)));
        if (n !== objetivo) {
          objetivo = n;
          pedir();
        }
        if (relleno.current) relleno.current.style.transform = `scaleX(${p})`;
        const c = Math.min(CAPITULOS.length - 1, Math.floor(p * CAPITULOS.length));
        if (c !== actual) {
          actual = c;
          setCapitulo(c);
        }
      },
    });

    return () => {
      st.kill();
      vigia.disconnect();
    };
  }, [reducido]);

  if (reducido) {
    return (
      <section id="el-fade" className={estilos.estatica} aria-labelledby="t-fade">
        <h2 id="t-fade" className={estilos.tituloEstatico}>
          El fade, paso a paso
        </h2>
        {CAPITULOS.map((c) => (
          <figure key={c.titulo} className={estilos.panel}>
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src={cuadroUrl(1280, c.cuadro)} alt="" width={1280} height={720} loading="lazy" />
            <figcaption>
              <h3>{c.titulo}</h3>
              <p>{c.texto}</p>
            </figcaption>
          </figure>
        ))}
      </section>
    );
  }

  return (
    <section ref={seccion} id="el-fade" className={estilos.seccion} aria-labelledby="t-fade">
      <h2 id="t-fade" className={estilos.solo}>
        El fade, paso a paso
      </h2>
      <div className={estilos.escena}>
        <canvas ref={canvas} className={estilos.lienzo} width={1280} height={720} aria-hidden="true" />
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
