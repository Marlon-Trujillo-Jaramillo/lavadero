import { formatoCOP, formatoDuracion, ruta } from '@/lib/formato';
import type { Servicio } from '@/lib/negocio';
import estilos from './Landing.module.css';

export function TarjetaServicio({ servicio, foto }: { servicio: Servicio; foto: string }) {
  return (
    <article className={estilos.tarjeta}>
      {/* eslint-disable-next-line @next/next/no-img-element */}
      <img src={ruta(foto)} alt="" width={640} height={420} loading="lazy" className={estilos.tarjetaFoto} />
      <div className={estilos.tarjetaCuerpo}>
        <h3>{servicio.nombre}</h3>
        <p className={estilos.secundario}>{servicio.descripcion}</p>
        <p className={estilos.tarjetaPie}>
          <span className={estilos.secundario}>{formatoDuracion(servicio.duracionMinutos)}</span>
          <strong className={estilos.precio}>{formatoCOP(servicio.precio)}</strong>
        </p>
      </div>
    </article>
  );
}
