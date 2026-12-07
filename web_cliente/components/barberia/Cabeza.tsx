import type { Opciones } from '@/lib/arma-tu-corte';
import estilos from './Cabeza.module.css';

/**
 * Cabeza de perfil en lineart, por capas. Cada capa siempre está en el DOM y se muestra
 * con opacidad (transición suave al cambiar de opción).
 * Los patrones y degradados viven en <DefinicionesCabeza /> (se monta una sola vez por página).
 */

// Geometría compartida (viewBox 0 0 400 500, mirando a la derecha).
const SILUETA =
  'M176 492 C182 450 184 418 176 384 C140 360 116 318 114 262 C112 170 170 92 246 92 ' +
  'C304 92 334 138 334 192 C334 206 337 216 342 226 C349 240 362 262 368 280 ' +
  'C369 288 360 292 352 292 C354 300 358 306 357 310 C354 313 351 314 351 316 ' +
  'C356 318 357 324 352 327 C349 330 348 335 350 340 C354 346 354 356 346 366 ' +
  'C340 374 328 380 314 382 C276 386 238 364 214 328';
const CUELLO = 'M312 382 C304 410 300 450 304 492';
// Zona lateral y trasera que cubre el pelo, bajo la masa de arriba.
const LADOS =
  'M330 168 L292 196 C280 214 262 232 236 246 L200 250 C186 280 176 330 178 380 ' +
  'C140 362 116 320 114 262 C112 220 114 200 116 180 C150 158 206 144 256 148 C292 150 318 156 330 168 Z';
const BARBA_PERFILADA =
  'M236 292 C246 336 280 370 314 378 C334 376 346 366 350 352 C350 346 348 342 349 338 ' +
  'C340 344 326 348 306 342 C280 334 256 316 238 292 Z';
const BARBA_COMPLETA =
  'M232 262 C236 340 280 404 330 404 C352 398 362 374 357 346 C354 334 356 324 352 322 ' +
  'C344 318 336 316 330 322 C320 330 304 322 292 312 C268 296 246 280 232 262 Z';

/** Rango vertical (y) del degradado de cada fade: 0% piel abajo, 100% pelo arriba. */
const FADES: Record<'bajo' | 'medio' | 'alto', [number, number]> = {
  bajo: [330, 262],
  medio: [270, 204],
  alto: [226, 172],
};

export function DefinicionesCabeza() {
  return (
    <svg className={estilos.defs} width="0" height="0" aria-hidden="true" focusable="false">
      <defs>
        <pattern id="cab-corto" width="3.2" height="3.2" patternUnits="userSpaceOnUse" patternTransform="rotate(-38)">
          <line x1="0" y1="0" x2="0" y2="2.2" className={estilos.hebra} />
        </pattern>
        <pattern id="cab-largo" width="4.5" height="13" patternUnits="userSpaceOnUse" patternTransform="rotate(-48)">
          <path d="M0 0 L0 10" className={estilos.hebra} />
        </pattern>
        <pattern id="cab-barba" width="4" height="4" patternUnits="userSpaceOnUse" patternTransform="rotate(24)">
          <line x1="0" y1="0" x2="0" y2="2.6" className={estilos.hebra} />
        </pattern>
        <clipPath id="cab-lados">
          <path d={LADOS} />
        </clipPath>
        {(Object.entries(FADES) as [string, [number, number]][]).map(([k, [y0, y1]]) => (
          <linearGradient key={k} id={`cab-grad-${k}`} gradientUnits="userSpaceOnUse" x1="0" y1={y0} x2="0" y2={y1}>
            <stop offset="0" className={estilos.paradaNula} />
            <stop offset="1" className={estilos.paradaPlena} />
          </linearGradient>
        ))}
        {(Object.keys(FADES) as (keyof typeof FADES)[]).map((k) => (
          <mask key={k} id={`cab-mascara-${k}`} maskUnits="userSpaceOnUse" x="0" y="0" width="400" height="500">
            <rect x="0" y="0" width="400" height="500" fill={`url(#cab-grad-${k})`} />
          </mask>
        ))}
      </defs>
    </svg>
  );
}

function Capa({ on, children }: { on: boolean; children: React.ReactNode }) {
  return (
    <g className={estilos.capa} data-on={on}>
      {children}
    </g>
  );
}

interface Props {
  /** "antes" muestra el pelo crecido; "despues" aplica las opciones. */
  modo: 'antes' | 'despues';
  opciones: Opciones;
}

export function Cabeza({ modo, opciones: o }: Props) {
  const antes = modo === 'antes';
  return (
    <svg
      className={estilos.cabeza}
      viewBox="0 0 400 500"
      preserveAspectRatio="xMidYMid slice"
      role="img"
      aria-label={antes ? 'Dibujo de la cabeza antes del corte' : 'Dibujo de la cabeza con el corte elegido'}
    >
      {/* Capa base: cabeza, rostro, cuello y capa de barbero. */}
      <g className={estilos.trazo}>
        <path d={SILUETA} className={estilos.relleno} />
        <path d={CUELLO} />
        <path d="M60 500 C100 462 150 470 176 488 M304 490 C332 470 362 474 392 500" />
        <path d="M214 262 C192 246 184 280 196 304 C202 318 216 326 226 318 C236 306 232 274 214 262 Z" />
        <path d="M208 276 C200 280 204 296 214 300" className={estilos.fino} />
        <path d="M316 216 Q327 208 338 216 Q327 222 316 216 Z" className={estilos.fino} />
        <circle cx="328" cy="216" r="2.4" className={estilos.punto} />
        <path d="M306 200 C320 190 336 192 343 201" className={estilos.grueso} />
        <path d="M346 287 C342 290 339 285 343 282" className={estilos.fino} />
        <path d="M340 322 C346 325 351 325 356 323" className={estilos.fino} />
        <path d="M338 298 C330 308 330 318 334 326" className={estilos.suave} />
      </g>

      {/* Pelo crecido (solo en "antes"). */}
      <Capa on={antes}>
        <g className={estilos.trazo}>
          <path
            d="M336 194 C352 150 346 92 300 62 C262 36 200 34 156 60 C112 86 84 130 88 190 C90 226 80 252 90 286 C98 316 82 338 104 366 C116 382 136 380 148 396 C162 410 182 404 194 414 C200 392 214 374 226 352 C236 330 246 308 262 280 C276 256 302 240 318 222 C328 212 334 204 336 194 Z"
            className={estilos.relleno}
          />
          <path d="M326 156 C308 96 236 62 160 90" />
          <path d="M304 178 C276 120 204 92 128 134" />
          <path d="M276 206 C246 154 176 132 108 184" />
          <path d="M244 244 C214 198 156 188 100 244" />
          <path d="M226 296 C192 252 140 262 100 312" />
          <path d="M214 346 C190 316 150 322 124 354" />
          <path d="M290 150 C274 130 250 120 226 122" className={estilos.fino} />
          <path d="M96 150 C82 200 88 250 108 290" className={estilos.fino} />
        </g>
      </Capa>

      {/* Lados y nuca: sin fade (largo clásico) o fade bajo, medio, alto. */}
      <Capa on={!antes && o.fade === 'sin'}>
        <g className={estilos.trazo}>
          <path d={LADOS} fill="url(#cab-largo)" className={estilos.sinRelleno} />
          <path d={LADOS} />
        </g>
      </Capa>
      {(Object.keys(FADES) as (keyof typeof FADES)[]).map((k) => (
        <Capa key={k} on={!antes && o.fade === k}>
          <g className={estilos.trazo}>
            <path d="M330 168 L292 196 C280 214 262 232 236 246 L200 250 C186 280 176 330 178 380" className={estilos.fino} />
            <g mask={`url(#cab-mascara-${k})`}>
              <path d={LADOS} fill="url(#cab-corto)" className={estilos.sinRelleno} />
            </g>
          </g>
        </Capa>
      ))}

      {/* Arriba. */}
      <Capa on={!antes && o.arriba === 'clasico'}>
        <g className={estilos.trazo}>
          <path
            d="M334 174 C352 110 322 44 244 44 C168 44 120 100 114 182 C150 156 206 142 256 146 C292 148 320 158 334 174 Z"
            className={estilos.relleno}
          />
          <path d="M328 150 C302 92 234 66 160 92" />
          <path d="M332 166 C298 112 230 86 148 126" />
          <path d="M320 128 C294 78 238 58 188 62" />
          <path d="M304 154 C266 120 214 114 142 148" />
          <path d="M252 146 C222 130 178 130 128 162" />
          <path d="M300 108 C282 82 258 70 232 70" className={estilos.fino} />
        </g>
      </Capa>
      <Capa on={!antes && o.arriba === 'texturizado'}>
        <g className={estilos.trazo}>
          <path
            d="M334 178 C342 160 346 148 338 138 L330 142 L334 122 L318 114 L314 96 L296 90 L286 70 L262 74 L248 56 L226 66 L204 54 L190 72 L166 70 L160 90 L138 98 L134 120 L116 140 L120 180 C150 158 206 144 256 148 C292 150 320 160 334 178 Z"
            className={estilos.relleno}
          />
          <path d="M316 148 l-14 -22 M300 142 l-16 -26 M282 132 l-12 -30 M262 126 l-10 -32 M242 122 l-6 -34 M222 120 l-2 -30 M202 122 l4 -28 M182 126 l8 -26 M162 130 l12 -22" />
          <path d="M310 160 l-20 -14 M286 152 l-22 -12 M262 150 l-20 -10 M236 148 l-22 -6 M210 148 l-22 0 M184 152 l-20 6 M160 158 l-18 10" className={estilos.fino} />
        </g>
      </Capa>

      {/* Barba. */}
      <Capa on={!antes && o.barba === 'perfilada'}>
        <g className={estilos.trazo}>
          <path d={BARBA_PERFILADA} fill="url(#cab-barba)" className={estilos.sinRelleno} />
          <path d="M238 292 C256 316 280 334 306 342 C326 348 340 344 349 338" className={estilos.realce} />
        </g>
      </Capa>
      <Capa on={!antes && o.barba === 'completa'}>
        <g className={estilos.trazo}>
          <path d={BARBA_COMPLETA} fill="url(#cab-barba)" className={estilos.sinRelleno} />
          <path d={BARBA_COMPLETA} />
          <path d="M330 322 C338 312 350 312 358 316 C350 322 340 326 330 322 Z" className={estilos.grueso} />
        </g>
      </Capa>

      {/* Extras. */}
      <Capa on={!antes && o.diseno}>
        <g className={estilos.trazo}>
          <path d="M296 192 C268 214 248 232 226 244" className={estilos.realce} />
          <path d="M262 190 C238 212 220 230 200 246" className={estilos.realce} />
          <path d="M228 188 C210 206 192 224 176 244" className={estilos.realce} />
        </g>
      </Capa>
      <Capa on={!antes && o.toalla}>
        <g className={estilos.trazo}>
          <path d="M150 474 C196 446 276 446 330 470 L332 500 L142 500 Z" className={estilos.relleno} />
          <path d="M164 482 C206 460 272 460 322 480" className={estilos.fino} />
          <path d="M344 430 C330 416 356 404 342 388 M366 440 C352 426 378 414 364 398" className={estilos.realce} />
        </g>
      </Capa>
    </svg>
  );
}
