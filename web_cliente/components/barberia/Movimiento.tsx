'use client';

import Lenis from 'lenis';
import 'lenis/dist/lenis.css';
import { useEffect } from 'react';
import { gsap, ScrollTrigger, useReducido } from '@/lib/movimiento';

/** Scroll suave (solo escritorio) y entrada de los bloques marcados con data-revelar. Todo off con reduced-motion. */
export function Movimiento() {
  const reducido = useReducido();

  useEffect(() => {
    if (reducido) return;
    const ctx = gsap.context(() => {
      gsap.utils.toArray<HTMLElement>('[data-revelar]').forEach((el) => {
        gsap.from(el, {
          y: 36,
          opacity: 0,
          duration: 1.1,
          ease: 'power3.out',
          scrollTrigger: { trigger: el, start: 'top 90%', once: true },
        });
      });
    });

    let lenis: Lenis | null = null;
    let tick: ((t: number) => void) | null = null;
    if (window.matchMedia('(hover: hover) and (pointer: fine)').matches && window.innerWidth >= 900) {
      lenis = new Lenis({ lerp: 0.09, anchors: true });
      lenis.on('scroll', ScrollTrigger.update);
      const l = lenis;
      tick = (t: number) => l.raf(t * 1000);
      gsap.ticker.add(tick);
      gsap.ticker.lagSmoothing(0);
    }

    return () => {
      if (tick) gsap.ticker.remove(tick);
      lenis?.destroy();
      ctx.revert();
    };
  }, [reducido]);

  return null;
}
