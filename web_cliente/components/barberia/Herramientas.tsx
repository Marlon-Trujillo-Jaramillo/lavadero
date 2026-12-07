/**
 * Ilustraciones propias de las herramientas (spec 027), en SVG para que se vean nítidas a
 * cualquier tamaño. Son decorativas: aria-hidden. Los data-* son los ganchos de la animación.
 */

/** Ángulo de apertura de cada hoja en reposo (sin JS o con reduced-motion). */
export const APERTURA_TIJERAS = 15;

function DegradadosMetal({ p }: { p: string }) {
  return (
    <>
      <linearGradient id={`${p}-oro`} x1="0" y1="0" x2="0" y2="1">
        <stop offset="0" stopColor="#f6e2a8" />
        <stop offset="0.28" stopColor="#dcb873" />
        <stop offset="0.6" stopColor="#9a7638" />
        <stop offset="0.82" stopColor="#d9b46c" />
        <stop offset="1" stopColor="#6e5226" />
      </linearGradient>
      <linearGradient id={`${p}-acero`} x1="0" y1="0" x2="0" y2="1">
        <stop offset="0" stopColor="#5d6066" />
        <stop offset="0.3" stopColor="#e9eaec" />
        <stop offset="0.52" stopColor="#ffffff" />
        <stop offset="0.7" stopColor="#a5a9b0" />
        <stop offset="1" stopColor="#3f4247" />
      </linearGradient>
      <linearGradient id={`${p}-filo`} x1="0" y1="0" x2="1" y2="0">
        <stop offset="0" stopColor="#ffffff" stopOpacity="0" />
        <stop offset="0.35" stopColor="#ffffff" stopOpacity="0.95" />
        <stop offset="1" stopColor="#ffffff" stopOpacity="0.15" />
      </linearGradient>
    </>
  );
}

/** Media tijera: una hoja hacia la derecha y su ojo al otro lado del eje (300, 180). */
function MediaTijera({ arriba }: { arriba: boolean }) {
  const s = arriba ? 1 : -1;
  const y = (v: number) => 180 + s * (v - 180);
  // Hoja: lomo curvo arriba, filo recto en el eje.
  const hoja = `M 262 ${y(176)} C 330 ${y(146)} 480 ${y(150)} 628 ${y(177)} C 631 ${y(178)} 631 ${y(180)} 627 ${y(180.5)} L 296 ${y(181)} Z`;
  const bisel = `M 300 ${y(180.5)} L 626 ${y(179.6)} L 600 ${y(173.5)} L 312 ${y(171)} Z`;
  // Brazo hacia el ojo, del lado opuesto a la hoja.
  const brazo = `M 304 ${y(186)} C 270 ${y(196)} 232 ${y(214)} 198 ${y(232)} L 190 ${y(214)} C 226 ${y(198)} 264 ${y(182)} 300 ${y(172)} Z`;
  const cy = y(246);
  const ojo = `M 196 ${cy} a 62 40 0 1 0 -124 0 a 62 40 0 1 0 124 0 Z M 184 ${cy} a 50 29 0 1 1 -100 0 a 50 29 0 1 1 100 0 Z`;
  return (
    <g data-hoja={arriba ? 'a' : 'b'} transform={`rotate(${-s * APERTURA_TIJERAS} 300 180)`}>
      <path d={hoja} fill="url(#tj-acero)" stroke="#2a2b2e" strokeWidth="0.8" />
      <path d={bisel} fill="url(#tj-filo)" opacity="0.55" />
      <path d={brazo} fill="url(#tj-oro)" stroke="#4a3818" strokeWidth="0.8" />
      <path d={ojo} fill="url(#tj-oro)" fillRule="evenodd" stroke="#4a3818" strokeWidth="0.8" />
      <path
        d={`M 90 ${y(236)} C 104 ${y(220)} 140 ${y(212)} 172 ${y(222)}`}
        fill="none"
        stroke="#fff6dc"
        strokeOpacity="0.55"
        strokeWidth="2"
        strokeLinecap="round"
      />
      {!arriba && (
        // Apoyadedos: el gancho del ojo inferior, típico de la tijera de barbero.
        <path
          d={`M 112 ${y(278)} C 96 ${y(300)} 70 ${y(314)} 44 ${y(312)} C 60 ${y(304)} 80 ${y(292)} 96 ${y(272)} Z`}
          fill="url(#tj-oro)"
          stroke="#4a3818"
          strokeWidth="0.8"
        />
      )}
    </g>
  );
}

export function Tijeras({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 640 360" aria-hidden="true" focusable="false" overflow="visible">
      <defs>
        <DegradadosMetal p="tj" />
        <linearGradient id="tj-hilo" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#e2c285" stopOpacity="0" />
          <stop offset="0.3" stopColor="#e2c285" />
          <stop offset="0.7" stopColor="#e2c285" />
          <stop offset="1" stopColor="#e2c285" stopOpacity="0" />
        </linearGradient>
        <radialGradient id="tj-tornillo" cx="0.35" cy="0.3" r="0.8">
          <stop offset="0" stopColor="#fff3cf" />
          <stop offset="0.45" stopColor="#d4af6a" />
          <stop offset="1" stopColor="#5c4420" />
        </radialGradient>
        <filter id="tj-sombra" x="-20%" y="-20%" width="140%" height="160%">
          <feDropShadow dx="0" dy="26" stdDeviation="20" floodColor="#000" floodOpacity="0.65" />
        </filter>
      </defs>

      {/* El hilo que cortan: dos mitades que se separan al cerrarse las hojas. */}
      <g data-hilo>
        <path data-hilo-arriba d="M 486 -150 C 482 -40 490 80 486 180" fill="none" stroke="url(#tj-hilo)" strokeWidth="2" />
        <path data-hilo-abajo d="M 486 180 C 482 290 490 420 486 520" fill="none" stroke="url(#tj-hilo)" strokeWidth="2" />
        <circle data-chispa cx="486" cy="180" r="10" fill="#fff3cf" opacity="0" />
      </g>

      <g filter="url(#tj-sombra)">
        <MediaTijera arriba={false} />
        <MediaTijera arriba />
        <circle cx="300" cy="180" r="13" fill="url(#tj-tornillo)" stroke="#4a3818" strokeWidth="1" />
        <path d="M 293 186 L 307 174" stroke="#4a3818" strokeWidth="2.2" strokeLinecap="round" />
      </g>
    </svg>
  );
}

/** Máquina vista de frente, filo arriba. El cable sale por abajo. viewBox 130 × 400. */
export function Maquina({ className }: { className?: string }) {
  const dientes = Array.from({ length: 19 }, (_, i) => 12 + i * 5.6);
  const estrias = Array.from({ length: 22 }, (_, i) => 168 + i * 7);
  return (
    <svg className={className} viewBox="0 0 130 400" aria-hidden="true" focusable="false" overflow="visible">
      <defs>
        <DegradadosMetal p="mq" />
        <linearGradient id="mq-cuerpo" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stopColor="#0b0a09" />
          <stop offset="0.22" stopColor="#25221d" />
          <stop offset="0.42" stopColor="#4a443b" />
          <stop offset="0.56" stopColor="#2a2621" />
          <stop offset="0.85" stopColor="#141210" />
          <stop offset="1" stopColor="#060505" />
        </linearGradient>
        <linearGradient id="mq-cable" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stopColor="#050505" />
          <stop offset="0.45" stopColor="#3a3631" />
          <stop offset="1" stopColor="#050505" />
        </linearGradient>
      </defs>

      <path d="M 65 394 C 64 520 90 640 58 900" fill="none" stroke="url(#mq-cable)" strokeWidth="11" strokeLinecap="round" />

      {/* Cuerpo: cilindro mate con banda dorada. */}
      <path
        d="M 7 64 C 7 58 11 55 17 55 H 113 C 119 55 123 58 123 64 L 117 356 C 115 384 98 397 65 397 C 32 397 15 384 13 356 Z"
        fill="url(#mq-cuerpo)"
        stroke="#000"
        strokeWidth="1"
      />
      {estrias.map((y) => (
        <path key={y} d={`M 20 ${y} H 110`} stroke="#ffffff" strokeOpacity="0.05" strokeWidth="1.4" />
      ))}
      <rect x="9" y="92" width="112" height="11" fill="url(#mq-oro)" />
      <rect x="15" y="336" width="100" height="5" fill="url(#mq-oro)" opacity="0.85" />
      <rect x="50" y="118" width="30" height="34" rx="8" fill="#0d0c0a" stroke="url(#mq-oro)" strokeWidth="2" />
      <rect x="56" y="122" width="18" height="14" rx="4" fill="url(#mq-oro)" />
      <text
        x="65"
        y="250"
        fill="#d4af6a"
        fillOpacity="0.75"
        fontFamily="Georgia, serif"
        fontSize="13"
        letterSpacing="5"
        textAnchor="middle"
        transform="rotate(-90 65 250)"
      >
        NAVAJA
      </text>
      <rect x="38" y="70" width="5" height="280" rx="2.5" fill="#ffffff" opacity="0.1" />

      {/* Cabezal: cuchilla fija con dientes y cuchilla móvil encima. */}
      {dientes.map((x) => (
        <path key={x} d={`M ${x} 22 L ${x + 1.4} 3 Q ${x + 2.2} 0 ${x + 3} 3 L ${x + 4.2} 22 Z`} fill="url(#mq-acero)" />
      ))}
      <rect x="6" y="20" width="118" height="38" rx="7" fill="url(#mq-acero)" stroke="#2a2b2e" strokeWidth="0.8" />
      <rect x="18" y="27" width="94" height="20" rx="4" fill="#9ea2a8" stroke="#45484d" strokeWidth="0.8" />
      <circle cx="32" cy="37" r="4" fill="url(#mq-oro)" />
      <circle cx="98" cy="37" r="4" fill="url(#mq-oro)" />
      <rect x="8" y="21" width="114" height="3" rx="1.5" fill="#ffffff" opacity="0.7" />
    </svg>
  );
}

/** Navaja abierta. El filo toca el contorno en (280, 86). viewBox 420 × 130. */
export function Navaja({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 420 130" aria-hidden="true" focusable="false" overflow="visible">
      <defs>
        <DegradadosMetal p="nv" />
        <linearGradient id="nv-cacha" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#3b3630" />
          <stop offset="0.35" stopColor="#14120f" />
          <stop offset="1" stopColor="#050505" />
        </linearGradient>
      </defs>
      {/* Cacha negra con pasadores dorados. */}
      <path d="M 156 48 L 22 62 C 8 64 6 82 20 84 L 156 74 Z" fill="url(#nv-cacha)" stroke="#000" strokeWidth="1" />
      <path d="M 150 52 L 26 64" stroke="#d4af6a" strokeOpacity="0.5" strokeWidth="1.2" />
      <circle cx="32" cy="73" r="4.5" fill="url(#nv-oro)" />
      {/* Hoja con lomo curvo; el filo es el borde inferior. */}
      <path
        d="M 150 40 L 392 32 C 410 32 418 46 412 60 L 400 92 C 398 96 394 97 390 96 L 166 82 C 156 81 150 74 150 66 Z"
        fill="url(#nv-acero)"
        stroke="#2a2b2e"
        strokeWidth="0.8"
      />
      <path d="M 170 80 L 390 94 L 392 86 L 172 72 Z" fill="url(#nv-filo)" opacity="0.7" />
      <path d="M 176 48 L 380 42" stroke="#d4af6a" strokeOpacity="0.55" strokeWidth="1" />
      <circle cx="160" cy="60" r="7" fill="url(#nv-oro)" stroke="#4a3818" strokeWidth="1" />
    </svg>
  );
}
