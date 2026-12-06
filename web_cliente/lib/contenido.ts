import type { Vertical } from './negocio';

export interface Contenido {
  carpeta: 'barberia' | 'lavadero';
  titular: string;
  tituloEscena: string;
  escena: { archivo: string; titulo: string; texto: string }[];
  fotosServicio: string[];
}

// Mismos textos que mobile_app/lib/features/client/catalog/contenido_inicio.dart.
const barberia: Contenido = {
  carpeta: 'barberia',
  titular: 'Tu silla te espera',
  tituloEscena: 'El ritual',
  escena: [
    { archivo: 'escena_1_corte', titulo: 'El corte', texto: 'Tijera y peine, a tu medida.' },
    { archivo: 'escena_2_fade', titulo: 'El fade', texto: 'Degradado limpio, sin saltos.' },
    { archivo: 'escena_3_barba', titulo: 'La barba', texto: 'Perfilada a navaja, línea por línea.' },
    { archivo: 'escena_4_toalla', titulo: 'Toalla caliente', texto: 'El cierre completo, sin afán.' },
  ],
  fotosServicio: [
    'galeria_1', 'galeria_2', 'galeria_3', 'galeria_4',
    'escena_1_corte', 'escena_2_fade', 'escena_3_barba', 'escena_4_toalla',
  ],
};

const lavadero: Contenido = {
  carpeta: 'lavadero',
  titular: 'Brillo de agencia',
  tituloEscena: 'Así lo lavamos',
  escena: [
    { archivo: 'escena_1_espuma', titulo: 'Espuma activa', texto: 'Afloja el barro sin rayar la pintura.' },
    { archivo: 'escena_2_llantas', titulo: 'Rines y llantas', texto: 'A mano, rayo por rayo.' },
    { archivo: 'escena_3_enjuague', titulo: 'Enjuague', texto: 'Agua a presión, de arriba abajo.' },
    { archivo: 'escena_4_brillo', titulo: 'Brillo', texto: 'Secado y acabado que se nota.' },
  ],
  fotosServicio: ['escena_4_brillo', 'escena_1_espuma', 'escena_2_llantas', 'escena_3_enjuague'],
};

export const contenidoDe = (v: Vertical): Contenido => (v === 'BARBERIA' ? barberia : lavadero);

export const fotoDe = (c: Contenido, archivo: string): string =>
  `/verticales/${c.carpeta}/${archivo}.jpg`;
