'use client';

import { useRef, useState } from 'react';
import type { Opciones } from '@/lib/arma-tu-corte';
import { Cabeza } from './Cabeza';
import estilos from './AntesDespues.module.css';

const PASO = 5;

export function AntesDespues({ opciones }: { opciones: Opciones }) {
  const [pos, setPos] = useState(50);
  const marco = useRef<HTMLDivElement>(null);
  const arrastrando = useRef(false);

  const desdePuntero = (x: number) => {
    const r = marco.current?.getBoundingClientRect();
    if (!r || r.width === 0) return;
    setPos(Math.min(100, Math.max(0, ((x - r.left) / r.width) * 100)));
  };

  return (
    <div
      ref={marco}
      className={estilos.marco}
      role="slider"
      tabIndex={0}
      aria-label="Comparar antes y después"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(pos)}
      aria-valuetext={`${Math.round(pos)}% del dibujo con el corte`}
      style={{ '--pos': `${pos}%` } as React.CSSProperties}
      onPointerDown={(e) => {
        arrastrando.current = true;
        e.currentTarget.setPointerCapture(e.pointerId);
        desdePuntero(e.clientX);
      }}
      onPointerMove={(e) => arrastrando.current && desdePuntero(e.clientX)}
      onPointerUp={() => (arrastrando.current = false)}
      onPointerCancel={() => (arrastrando.current = false)}
      onKeyDown={(e) => {
        const delta = e.key === 'ArrowLeft' || e.key === 'ArrowDown' ? -PASO : e.key === 'ArrowRight' || e.key === 'ArrowUp' ? PASO : 0;
        if (delta) setPos((p) => Math.min(100, Math.max(0, p + delta)));
        else if (e.key === 'Home') setPos(0);
        else if (e.key === 'End') setPos(100);
        else return;
        e.preventDefault();
      }}
    >
      <div className={estilos.capa}>
        <Cabeza modo="antes" opciones={opciones} />
      </div>
      <div className={`${estilos.capa} ${estilos.despues}`}>
        <Cabeza modo="despues" opciones={opciones} />
      </div>
      <span className={`${estilos.etiqueta} ${estilos.izq}`} aria-hidden="true">
        Antes
      </span>
      <span className={`${estilos.etiqueta} ${estilos.der}`} aria-hidden="true">
        Después
      </span>
      <span className={estilos.linea} aria-hidden="true">
        <span className={estilos.perilla}>
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <path d="M9 6l-6 6 6 6M15 6l6 6-6 6" />
          </svg>
        </span>
      </span>
    </div>
  );
}
