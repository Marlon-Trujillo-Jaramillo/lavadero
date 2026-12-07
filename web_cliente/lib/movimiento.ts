'use client';

import { gsap } from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { useSyncExternalStore } from 'react';

if (typeof window !== 'undefined') gsap.registerPlugin(ScrollTrigger);

export { gsap, ScrollTrigger };

const CONSULTA = '(prefers-reduced-motion: reduce)';

function suscribir(aviso: () => void): () => void {
  const m = window.matchMedia(CONSULTA);
  m.addEventListener('change', aviso);
  return () => m.removeEventListener('change', aviso);
}

/** true si la persona pidió menos movimiento. En el servidor es false (se corrige al hidratar). */
export function useReducido(): boolean {
  return useSyncExternalStore(
    suscribir,
    () => window.matchMedia(CONSULTA).matches,
    () => false,
  );
}

const sinSuscripcion = () => () => {};

/** false en el servidor y en la hidratación; true después (evita setState en un efecto). */
export function useHidratado(): boolean {
  return useSyncExternalStore(sinSuscripcion, () => true, () => false);
}
