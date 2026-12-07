'use client';

import { useEffect, useMemo, useState } from 'react';
import { instanteDelDia, pedirHorarios, proximosDias } from '@/lib/horarios';
import { armarMensaje, enlaceWhatsApp, horaCorta } from '@/lib/mensaje-reserva';
import estilos from './Horarios.module.css';

type Estado = { tipo: 'cargando' } | { tipo: 'error' } | { tipo: 'ok'; horas: Date[] };

interface Props {
  slug: string;
  servicioId: string;
  descripcion: string;
  negocio: string;
}

const chipDia = (fecha: string) => {
  const p = Object.fromEntries(
    new Intl.DateTimeFormat('es-CO', { timeZone: 'America/Bogota', weekday: 'short', day: 'numeric' })
      .formatToParts(instanteDelDia(fecha))
      .map((x) => [x.type, x.value.replace(/\./g, '')]),
  );
  return `${p.weekday} ${p.day}`;
};

export function Horarios({ slug, servicioId, descripcion, negocio }: Props) {
  // Este componente solo se monta tras el clic en "Ver horarios": no hay riesgo de hidratación.
  const [dias] = useState(() => proximosDias(new Date()));
  const [dia, setDia] = useState(dias[0] ?? '');
  const [intento, setIntento] = useState(0);
  const [resultado, setResultado] = useState<{ clave: string; estado: Estado } | null>(null);
  const [elegida, setElegida] = useState<{ clave: string; hora: Date } | null>(null);

  const clave = `${servicioId}|${dia}|${intento}`;
  const claveHora = `${servicioId}|${dia}`;
  const estado: Estado = resultado?.clave === clave ? resultado.estado : { tipo: 'cargando' };
  const hora = elegida?.clave === claveHora ? elegida.hora : null;

  useEffect(() => {
    let vigente = true;
    pedirHorarios(slug, servicioId, dia).then(
      (horas) => vigente && setResultado({ clave, estado: { tipo: 'ok', horas } }),
      () => vigente && setResultado({ clave, estado: { tipo: 'error' } }),
    );
    return () => {
      vigente = false;
    };
  }, [slug, servicioId, dia, clave]);

  const numero = process.env.NEXT_PUBLIC_NEGOCIO_WHATSAPP;
  const enlace = useMemo(
    () => (hora ? enlaceWhatsApp(numero, armarMensaje({ descripcion, instante: hora, negocio })) : null),
    [hora, numero, descripcion, negocio],
  );

  return (
    <div className={estilos.horarios}>
      <div role="group" aria-label="Día" className={estilos.chips}>
        {dias.map((d) => (
          <button key={d} type="button" className={estilos.chip} aria-pressed={d === dia} onClick={() => setDia(d)}>
            {chipDia(d)}
          </button>
        ))}
      </div>

      <div className={estilos.zona} aria-live="polite">
        {estado.tipo === 'cargando' && <p className={estilos.mensaje}>Buscando horarios…</p>}
        {estado.tipo === 'error' && (
          <div className={estilos.mensaje}>
            <p>No pudimos cargar los horarios.</p>
            <button type="button" className={estilos.reintentar} onClick={() => setIntento((i) => i + 1)}>
              Reintentar
            </button>
          </div>
        )}
        {estado.tipo === 'ok' && estado.horas.length === 0 && <p className={estilos.mensaje}>Sin horarios ese día</p>}
        {estado.tipo === 'ok' && estado.horas.length > 0 && (
          <div role="group" aria-label="Hora" className={estilos.chips}>
            {estado.horas.map((h) => (
              <button
                key={h.toISOString()}
                type="button"
                className={estilos.chip}
                aria-pressed={hora?.getTime() === h.getTime()}
                onClick={() => setElegida({ clave: claveHora, hora: h })}
              >
                {horaCorta(h)}
              </button>
            ))}
          </div>
        )}
      </div>

      {!numero ? (
        <p className={estilos.cta} data-desactivado="true">
          Reserva en la app
        </p>
      ) : enlace ? (
        <a className={estilos.cta} href={enlace} target="_blank" rel="noopener noreferrer">
          Reservar por WhatsApp
        </a>
      ) : (
        <p className={estilos.cta} data-desactivado="true">
          Elige una hora para reservar
        </p>
      )}
    </div>
  );
}
