'use client';

import { useState } from 'react';
import { Horarios } from '@/components/barberia/Horarios';
import { formatoCOP, formatoDuracion } from '@/lib/formato';
import type { Negocio } from '@/lib/negocio';
import estilos from './Reserva.module.css';

/** Reserva (spec 028, escena 3): eliges el lavado y ves los horarios libres de ese servicio. */
export function Reserva({ negocio }: { negocio: Negocio }) {
  const [id, setId] = useState(negocio.servicios[0]?.id ?? '');
  const [verHorarios, setVerHorarios] = useState(false);
  const elegido = negocio.servicios.find((s) => s.id === id);

  return (
    <section id="reserva" className={estilos.seccion} aria-labelledby="t-reserva">
      <div className={estilos.contenedor}>
        <header className={estilos.cabecera} data-revelar>
          <p className={estilos.etiqueta}>Sin filas</p>
          <h2 id="t-reserva">Reserva tu lavado</h2>
          <p className={estilos.bajada}>Elige el servicio y la hora. Llegas y tu carro entra directo al túnel.</p>
        </header>

        <fieldset className={estilos.lista} data-revelar>
          <legend>Servicio</legend>
          {negocio.servicios.map((s) => (
            <label key={s.id} className={estilos.opcion}>
              <input
                type="radio"
                name="servicio"
                checked={s.id === id}
                onChange={() => {
                  setId(s.id);
                  setVerHorarios(false);
                }}
              />
              <span className={estilos.nombre}>{s.nombre}</span>
              <span className={estilos.dato}>{formatoDuracion(s.duracionMinutos)}</span>
              <span className={estilos.precio}>{formatoCOP(s.precio)}</span>
            </label>
          ))}
        </fieldset>

        {elegido && (
          <button
            type="button"
            className={estilos.boton}
            aria-expanded={verHorarios}
            aria-controls="horarios-libres"
            onClick={() => setVerHorarios((v) => !v)}
          >
            {verHorarios ? 'Ocultar horarios' : 'Ver horarios'}
          </button>
        )}

        {verHorarios && elegido && (
          <div id="horarios-libres" className={estilos.horarios}>
            <h3>Elige tu hora</h3>
            <Horarios slug={negocio.slug} servicioId={elegido.id} descripcion={elegido.nombre} negocio={negocio.nombre} />
          </div>
        )}
      </div>
    </section>
  );
}
