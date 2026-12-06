const cop = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  maximumFractionDigits: 0,
});

export const formatoCOP = (valor: number): string => cop.format(valor);

export const formatoDuracion = (min: number): string => {
  if (min < 60) return `${min} min`;
  const h = Math.floor(min / 60);
  const m = min % 60;
  return m === 0 ? `${h} h` : `${h} h ${m} min`;
};

/** Prefijo de despliegue (GitHub Pages) para recursos de /public. */
export const ruta = (p: string): string => `${process.env.NEXT_PUBLIC_BASE_PATH ?? ''}${p}`;

export const urlMapa = (direccion: string): string =>
  `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(direccion)}`;
