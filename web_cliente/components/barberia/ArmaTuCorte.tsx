'use client';

import { useState } from 'react';
import {
  OPCIONES_INICIALES,
  descripcion,
  opcionesDisponibles,
  serviciosDe,
  totales,
  type Arriba,
  type Barba,
  type Fade,
  type Opciones,
} from '@/lib/arma-tu-corte';
import { formatoCOP, formatoDuracion } from '@/lib/formato';
import type { Negocio } from '@/lib/negocio';
import { AntesDespues } from './AntesDespues';
import { DefinicionesCabeza } from './Cabeza';
import { Horarios } from './Horarios';
import estilos from './ArmaTuCorte.module.css';

const ETIQUETAS = {
  bajo: 'Bajo',
  medio: 'Medio',
  alto: 'Alto',
  clasico: 'Clásico',
  texturizado: 'Texturizado',
  perfilada: 'Perfilada',
  completa: 'Completa',
} as const;

function Grupo<T extends string>(props: {
  titulo: string;
  valor: T;
  opciones: readonly T[];
  etiqueta?: (v: T) => string;
  onCambio: (v: T) => void;
}) {
  const { titulo, valor, opciones, onCambio } = props;
  const etiqueta = props.etiqueta ?? ((v: T) => (ETIQUETAS as Record<string, string>)[v] ?? v);
  if (opciones.length < 2) return null;
  return (
    <fieldset className={estilos.grupo}>
      <legend>{titulo}</legend>
      <div className={estilos.opciones}>
        {opciones.map((v) => (
          <label key={v} className={estilos.opcion}>
            <input type="radio" name={titulo} checked={valor === v} onChange={() => onCambio(v)} />
            <span>{etiqueta(v)}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}

function Extra({ texto, marcado, onCambio }: { texto: string; marcado: boolean; onCambio: (v: boolean) => void }) {
  return (
    <label className={estilos.opcion}>
      <input type="checkbox" checked={marcado} onChange={(e) => onCambio(e.target.checked)} />
      <span>{texto}</span>
    </label>
  );
}

export function ArmaTuCorte({ negocio }: { negocio: Negocio }) {
  const [o, setO] = useState<Opciones>(() => {
    const d = opcionesDisponibles(negocio.servicios);
    return { ...OPCIONES_INICIALES, fade: d.fade[0] ?? 'sin' };
  });
  const [verHorarios, setVerHorarios] = useState(false);
  const disp = opcionesDisponibles(negocio.servicios);
  const lista = serviciosDe(o, negocio.servicios);
  const total = totales(lista);
  const principal = lista[0];

  return (
    <section id="arma-tu-corte" className={estilos.seccion} aria-labelledby="t-arma">
      <DefinicionesCabeza />
      <div className={estilos.contenedor}>
        <header className={estilos.cabecera} data-revelar>
          <p className={estilos.etiqueta}>Hecho a tu medida</p>
          <h2 id="t-arma">Arma tu corte</h2>
          <p className={estilos.bajada}>
            Elige tu estilo, mira cómo queda y reserva la hora. El precio y el tiempo salen de los servicios reales de {negocio.nombre}.
          </p>
        </header>

        <div className={estilos.rejilla}>
          <div data-revelar>
            <AntesDespues opciones={o} />
            <p className={estilos.ayuda}>Arrastra el control para comparar.</p>
          </div>

          <div className={estilos.panel} data-revelar>
            <Grupo<Fade> titulo="Fade" etiqueta={(v) => (v === 'sin' ? 'Sin fade' : ETIQUETAS[v])} valor={o.fade} opciones={disp.fade} onCambio={(fade) => setO({ ...o, fade })} />
            <Grupo<Arriba> titulo="Arriba" valor={o.arriba} opciones={disp.arriba} onCambio={(arriba) => setO({ ...o, arriba })} />
            <Grupo<Barba> titulo="Barba" etiqueta={(v) => (v === 'sin' ? 'Sin barba' : ETIQUETAS[v])} valor={o.barba} opciones={disp.barba} onCambio={(barba) => setO({ ...o, barba })} />
            {(disp.diseno || disp.toalla) && (
              <fieldset className={estilos.grupo}>
                <legend>Extras</legend>
                <div className={estilos.opciones}>
                  {disp.diseno && <Extra texto="Diseño y líneas" marcado={o.diseno} onCambio={(diseno) => setO({ ...o, diseno })} />}
                  {disp.toalla && <Extra texto="Toalla caliente" marcado={o.toalla} onCambio={(toalla) => setO({ ...o, toalla })} />}
                </div>
              </fieldset>
            )}

            <div className={estilos.resumen}>
              <p className={estilos.eleccion}>{descripcion(o)}</p>
              <ul className={estilos.detalle}>
                {lista.map((s) => (
                  <li key={s.id}>
                    <span>{s.nombre}</span>
                    <span>{formatoCOP(s.precio)}</span>
                  </li>
                ))}
              </ul>
              <div className={estilos.totales} aria-live="polite">
                <span>
                  Duración <strong data-testid="duracion">{formatoDuracion(total.duracionMinutos)}</strong>
                </span>
                <span>
                  Total <strong className={estilos.precio} data-testid="total">{formatoCOP(total.precio)}</strong>
                </span>
              </div>
              {principal && (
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
            </div>
          </div>
        </div>

        {verHorarios && principal && (
          <div id="horarios-libres" className={estilos.reserva}>
            <h3>Elige tu hora</h3>
            <Horarios slug={negocio.slug} servicioId={principal.id} descripcion={descripcion(o)} negocio={negocio.nombre} />
          </div>
        )}
      </div>
    </section>
  );
}
