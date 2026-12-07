/**
 * Escena "El oficio" sin framework (spec 027/028): dibuja la nuca en un canvas y coloca la
 * máquina y la navaja (elementos HTML con su SVG) según el progreso. La usan la web en Next
 * (ElOficio) y las landings HTML (bundle IIFE de `npm run escenas`).
 */
import {
  ALTO,
  ANCHO,
  CABEZA,
  FASES,
  brilloFinal,
  caidaDe,
  crearCabellos,
  estadoLinea,
  largoDe,
  lineaNuca,
  poseMaquina,
  poseNavaja,
  xNavaja,
  type Cabello,
} from './oficio';

export { capituloDe } from './oficio';

const NAVAJA_K = 0.9;

export interface Encuadre {
  s: number;
  ox: number;
  oy: number;
}

export function encuadreDe(w: number, h: number, completo: boolean): Encuadre {
  if (completo) {
    const s = Math.min((w * 0.95) / ANCHO, (h * 0.98) / ALTO);
    return { s, ox: w / 2 - (ANCHO / 2) * s, oy: h - ALTO * s };
  }
  if (w >= 900) {
    const s = Math.min((h * 0.94) / ALTO, (w * 0.56) / ANCHO);
    return { s, ox: w * 0.66 - (ANCHO / 2) * s, oy: h - ALTO * s };
  }
  const s = Math.min((w * 1.08) / ANCHO, (h * 0.62) / ALTO);
  return { s, ox: w / 2 - (ANCHO / 2) * s, oy: h * 0.64 - ALTO * s };
}

/** Capa fija: fondo, hombros, orejas y cuero cabelludo. Se pinta una vez por tamaño. */
function pintarFondo(c: CanvasRenderingContext2D, w: number, h: number, e: Encuadre, dpr: number) {
  c.setTransform(dpr, 0, 0, dpr, 0, 0);
  c.fillStyle = '#0e0d0b';
  c.fillRect(0, 0, w, h);
  const cx = e.ox + CABEZA.cx * e.s;
  const cy = e.oy + CABEZA.cy * e.s;
  const foco = c.createRadialGradient(cx, cy, 0, cx, cy, 760 * e.s);
  foco.addColorStop(0, 'rgba(212,175,106,0.16)');
  foco.addColorStop(0.5, 'rgba(212,175,106,0.05)');
  foco.addColorStop(1, 'rgba(212,175,106,0)');
  c.fillStyle = foco;
  c.fillRect(0, 0, w, h);

  c.setTransform(e.s * dpr, 0, 0, e.s * dpr, e.ox * dpr, e.oy * dpr);

  // Cabeza, cuello y hombros en una sola silueta: la nuca se funde con el cuello, sin "barbilla".
  const silueta = () => {
    c.beginPath();
    // Mismo sentido de giro que el cuello: así la unión no deja un hueco (regla nonzero).
    c.ellipse(CABEZA.cx, CABEZA.cy, CABEZA.rx, CABEZA.ry, 0, 0, Math.PI * 2, true);
    c.moveTo(318, 740);
    c.bezierCurveTo(338, 840, 374, 900, 370, 960);
    c.bezierCurveTo(366, 995, 352, 1015, 336, 1026);
    c.bezierCurveTo(250, 1066, 130, 1100, 20, 1210);
    c.lineTo(980, 1210);
    c.bezierCurveTo(870, 1100, 750, 1066, 664, 1026);
    c.bezierCurveTo(648, 1015, 634, 995, 630, 960);
    c.bezierCurveTo(626, 900, 662, 840, 682, 740);
    c.closePath();
  };
  const piel = c.createLinearGradient(120, 0, 880, 0);
  piel.addColorStop(0, '#3a281d');
  piel.addColorStop(0.42, '#8f6548');
  piel.addColorStop(0.62, '#a97b58');
  piel.addColorStop(1, '#3d2a1f');
  c.fillStyle = piel;
  silueta();
  c.fill();
  // Luz desde arriba a la derecha sobre el cráneo.
  const cuero = c.createRadialGradient(580, 430, 30, 520, 560, 460);
  cuero.addColorStop(0, 'rgba(190,145,103,0.95)');
  cuero.addColorStop(0.6, 'rgba(140,96,68,0.35)');
  cuero.addColorStop(1, 'rgba(60,40,28,0)');
  c.fillStyle = cuero;
  silueta();
  c.fill();
  const sombraCuello = c.createRadialGradient(500, 900, 20, 500, 910, 240);
  sombraCuello.addColorStop(0, 'rgba(10,7,5,0.42)');
  sombraCuello.addColorStop(1, 'rgba(10,7,5,0)');
  c.fillStyle = sombraCuello;
  silueta();
  c.fill();
  // Surco de la columna: una sombra alargada y difusa, sin bordes.
  c.save();
  c.translate(500, 990);
  c.scale(1, 5.5);
  const surco = c.createRadialGradient(0, 0, 0, 0, 0, 24);
  surco.addColorStop(0, 'rgba(20,12,8,0.3)');
  surco.addColorStop(1, 'rgba(20,12,8,0)');
  c.fillStyle = surco;
  c.beginPath();
  c.arc(0, 0, 24, 0, Math.PI * 2);
  c.fill();
  c.restore();

  // Orejas.
  for (const lado of [-1, 1]) {
    c.save();
    c.translate(500 + lado * 296, 572);
    c.rotate((lado * 9 * Math.PI) / 180);
    const oreja = c.createRadialGradient(lado * 8, -10, 4, 0, 0, 80);
    oreja.addColorStop(0, '#a87a58');
    oreja.addColorStop(0.7, '#7a543b');
    oreja.addColorStop(1, '#3f2b1f');
    c.fillStyle = oreja;
    c.beginPath();
    c.ellipse(0, 0, 36, 74, 0, 0, Math.PI * 2);
    c.fill();
    c.strokeStyle = 'rgba(40,25,17,0.55)';
    c.lineWidth = 5;
    c.beginPath();
    c.ellipse(lado * 4, 2, 20, 52, 0, -Math.PI / 2, Math.PI / 2, lado < 0);
    c.stroke();
    c.restore();
  }

  // Sombra del degradado: el cuero se oscurece al subir, como la raíz del pelo.
  c.save();
  c.beginPath();
  c.ellipse(CABEZA.cx, CABEZA.cy, CABEZA.rx, CABEZA.ry, 0, 0, Math.PI * 2);
  c.clip();
  const raiz = c.createLinearGradient(0, 850, 0, 560);
  raiz.addColorStop(0, 'rgba(26,18,12,0)');
  raiz.addColorStop(0.45, 'rgba(26,18,12,0.42)');
  raiz.addColorStop(1, 'rgba(22,15,10,0.9)');
  c.fillStyle = raiz;
  c.fillRect(150, 150, 700, 720);
  c.restore();
}

function trazo(c: CanvasRenderingContext2D, k: Cabello, largo: number) {
  const tx = k.x + k.dx * largo;
  const ty = k.y + k.dy * largo + largo * 0.08;
  const mx = (k.x + tx) / 2 - k.dy * k.curva * largo * 0.5;
  const my = (k.y + ty) / 2 + k.dx * k.curva * largo * 0.5;
  c.moveTo(k.x, k.y);
  c.quadraticCurveTo(mx, my, tx, ty);
}

function pintar(
  c: CanvasRenderingContext2D,
  fondo: HTMLCanvasElement,
  cabellos: Cabello[],
  e: Encuadre,
  dpr: number,
  p: number,
  conHerramientas: boolean,
) {
  c.setTransform(1, 0, 0, 1, 0, 0);
  c.drawImage(fondo, 0, 0);
  c.setTransform(e.s * dpr, 0, 0, e.s * dpr, e.ox * dpr, e.oy * dpr);
  c.lineCap = 'round';

  const largos = cabellos.map((k) => largoDe(k, p));
  const brillo = brilloFinal(p);

  // Pelo: base oscura, mechones claros, luz de borde dorada y el brillo final.
  c.strokeStyle = '#140f0b';
  c.lineWidth = 2.7;
  c.beginPath();
  cabellos.forEach((k, i) => !k.claro && largos[i]! >= 9 && trazo(c, k, largos[i]!));
  c.stroke();
  // La sombra del fade: pelo al ras, más fino y translúcido, para que se lea como degradado.
  c.strokeStyle = 'rgba(20,15,11,0.7)';
  c.lineWidth = 1.7;
  c.beginPath();
  cabellos.forEach((k, i) => !k.claro && largos[i]! < 9 && trazo(c, k, largos[i]! + 1.5));
  c.stroke();
  c.strokeStyle = '#3d3024';
  c.lineWidth = 2.1;
  c.beginPath();
  cabellos.forEach((k, i) => k.claro && trazo(c, k, largos[i]!));
  c.stroke();

  for (const [min, alfa] of [
    [0.3, 0.28],
    [0.6, 0.5],
    [0.85, 0.75],
  ] as const) {
    c.strokeStyle = `rgba(226,194,133,${alfa})`;
    c.lineWidth = 1.2;
    c.beginPath();
    cabellos.forEach((k, i) => k.borde >= min && k.borde < min + 0.3 && largos[i]! > 6 && trazo(c, k, largos[i]!));
    c.stroke();
  }

  if (brillo !== null) {
    // Brillo suave: tres bandas de intensidad decreciente alrededor del centro.
    for (const [ancho, alfa] of [
      [0.07, 0.1],
      [0.045, 0.14],
      [0.02, 0.2],
    ] as const) {
      c.strokeStyle = `rgba(244,222,170,${alfa})`;
      c.lineWidth = 1.2;
      c.beginPath();
      cabellos.forEach((k, i) => {
        const q = ((k.x - 200) / 600) * 0.7 + ((k.y - 150) / 750) * 0.3;
        if (Math.abs(q - brillo) < ancho && largos[i]! > 6) trazo(c, k, largos[i]!);
      });
      c.stroke();
    }
  }

  // Mechones cortados que caen (cada segundo cabello, para no saturar).
  for (const [desde, alfa] of [
    [0, 0.85],
    [0.5, 0.4],
  ] as const) {
    c.strokeStyle = `rgba(20,15,11,${alfa})`;
    c.lineWidth = 2.3;
    c.beginPath();
    for (let i = 0; i < cabellos.length; i += 2) {
      const k = cabellos[i]!;
      const f = caidaDe(k, p);
      if (f < desde || f >= desde + 0.5) continue;
      const trozo = (k.largo - k.corto) * 0.55;
      if (trozo < 8) continue;
      const bx = k.x + k.dx * k.corto + k.curva * f * 70;
      const by = k.y + k.dy * k.corto + f * f * 460;
      const giro = k.curva * f * 2.4;
      const cos = Math.cos(giro);
      const sen = Math.sin(giro);
      c.moveTo(bx, by);
      c.lineTo(bx + (k.dx * cos - k.dy * sen) * trozo, by + (k.dx * sen + k.dy * cos) * trozo);
    }
    c.stroke();
  }

  // Contorno dorado: lo que ya pasó la navaja brilla más.
  const { trazado, intensidad } = estadoLinea(p);
  if (trazado > 0) {
    const desde = 214;
    const hasta = desde + (786 - desde) * trazado;
    const enNavaja = p > FASES.navaja[0] && p < FASES.final[0] + 0.08;
    const corte = enNavaja ? Math.min(hasta, xNavaja(p)) : desde;
    const linea = (a: number, b: number, alfa: number, ancho: number) => {
      if (b <= a) return;
      c.strokeStyle = `rgba(226,194,133,${alfa})`;
      c.lineWidth = ancho;
      c.beginPath();
      c.moveTo(a, lineaNuca(a));
      for (let x = a + 6; x < b; x += 6) c.lineTo(x, lineaNuca(x));
      c.lineTo(b, lineaNuca(b));
      c.stroke();
    };
    c.shadowColor = 'rgba(226,194,133,0.8)';
    c.shadowBlur = 14 * dpr;
    linea(desde, corte, 1, 3);
    c.shadowBlur = 8 * dpr;
    linea(corte, hasta, intensidad, 2.4);
    c.shadowBlur = 0;
    if (trazado < 1) {
      const py = lineaNuca(hasta);
      const punta = c.createRadialGradient(hasta, py, 0, hasta, py, 26);
      punta.addColorStop(0, 'rgba(255,240,205,0.95)');
      punta.addColorStop(1, 'rgba(255,240,205,0)');
      c.fillStyle = punta;
      c.beginPath();
      c.arc(hasta, py, 26, 0, Math.PI * 2);
      c.fill();
    }
  }

  // Sombras de las herramientas sobre la cabeza: les dan profundidad.
  if (conHerramientas) {
    const m = poseMaquina(p);
    if (m.visible && m.y < 1100) sombra(c, m.x + 34, m.y + 170, 74, 190, (m.rot * Math.PI) / 180, 0.42 / m.escala);
    const n = poseNavaja(p);
    if (n.visible) sombra(c, n.x + 14, n.y + 20, 150, 22, (n.rot * Math.PI) / 180, 0.38 * n.opacidad);
  }

  // Los hombros se funden con el fondo.
  const pie = c.createLinearGradient(0, 1000, 0, ALTO);
  pie.addColorStop(0, 'rgba(14,13,11,0)');
  pie.addColorStop(1, 'rgba(14,13,11,1)');
  c.fillStyle = pie;
  c.fillRect(-2000, 1000, ANCHO + 4000, ALTO - 1000);
  c.fillStyle = 'rgb(14,13,11)';
  c.fillRect(-2000, ALTO - 1, ANCHO + 4000, 2000);
}

function sombra(c: CanvasRenderingContext2D, x: number, y: number, rx: number, ry: number, giro: number, alfa: number) {
  c.save();
  c.translate(x, y);
  c.rotate(giro);
  c.scale(1, ry / rx);
  const g = c.createRadialGradient(0, 0, 0, 0, 0, rx);
  g.addColorStop(0, `rgba(0,0,0,${alfa})`);
  g.addColorStop(1, 'rgba(0,0,0,0)');
  c.fillStyle = g;
  c.beginPath();
  c.arc(0, 0, rx, 0, Math.PI * 2);
  c.fill();
  c.restore();
}

export interface OpcionesOficio {
  /** Caja que define el tamaño de la escena (el canvas la llena). */
  caja: HTMLElement;
  lienzo: HTMLCanvasElement;
  /** Contenedores de los SVG de la máquina y la navaja; sin ellos no se dibujan herramientas. */
  maquina?: HTMLElement | null;
  navaja?: HTMLElement | null;
  /** Encuadre de figura completa (reduced motion o un cuadro fijo). */
  completo?: boolean;
  /** Progreso con el que arranca, sin animar (por defecto 1 si es completo, si no 0). */
  progresoInicial?: number;
  /** Recibe el progreso suavizado en cada cuadro. */
  alCambiar?: (p: number) => void;
}

export interface Oficio {
  /** Nuevo progreso objetivo (0..1); la escena lo persigue con inercia. */
  irA: (p: number) => void;
  destruir: () => void;
}

export function montarOficio(o: OpcionesOficio): Oficio {
  const c = o.lienzo.getContext('2d');
  const cabellos = crearCabellos();
  const fondo = document.createElement('canvas');
  const herramientas = Boolean(o.maquina && o.navaja) && !o.completo;
  let e: Encuadre = { s: 1, ox: 0, oy: 0 };
  let dpr = 1;
  let objetivo = o.progresoInicial ?? (o.completo ? 1 : 0);
  let actual = objetivo;
  let cuadro = 0;

  const colocar = (p: number) => {
    const m = o.maquina;
    const n = o.navaja;
    if (!m || !n) return;
    const pm = poseMaquina(p);
    m.style.visibility = pm.visible ? 'visible' : 'hidden';
    if (pm.visible) {
      const w = 130 * e.s;
      m.style.width = `${w}px`;
      m.style.transform = `translate3d(${e.ox + pm.x * e.s - w / 2}px, ${e.oy + pm.y * e.s}px, 0) rotate(${pm.rot}deg) scale(${pm.escala})`;
    }
    const pn = poseNavaja(p);
    n.style.visibility = pn.visible ? 'visible' : 'hidden';
    if (pn.visible) {
      const k = e.s * NAVAJA_K;
      n.style.width = `${420 * k}px`;
      n.style.transformOrigin = `${280 * k}px ${86 * k}px`;
      n.style.opacity = String(pn.opacidad);
      n.style.transform = `translate3d(${e.ox + pn.x * e.s - 280 * k}px, ${e.oy + pn.y * e.s - 86 * k}px, 0) rotate(${pn.rot}deg)`;
    }
  };

  const dibujar = () => {
    if (!c) return;
    pintar(c, fondo, cabellos, e, dpr, actual, herramientas);
    if (herramientas) colocar(actual);
    o.alCambiar?.(actual);
  };

  // El progreso persigue al objetivo con inercia: suave también en móvil, sin Lenis.
  const seguir = () => {
    const d = objetivo - actual;
    actual = Math.abs(d) < 0.0004 ? objetivo : actual + d * 0.12;
    dibujar();
    cuadro = actual === objetivo ? 0 : requestAnimationFrame(seguir);
  };

  const medir = () => {
    const w = o.caja.clientWidth;
    const h = o.caja.clientHeight;
    if (!w || !h) return;
    dpr = Math.min(2, window.devicePixelRatio || 1);
    e = encuadreDe(w, h, Boolean(o.completo));
    for (const lz of [o.lienzo, fondo]) {
      lz.width = Math.round(w * dpr);
      lz.height = Math.round(h * dpr);
    }
    const cf = fondo.getContext('2d');
    if (cf) pintarFondo(cf, w, h, e, dpr);
    dibujar();
  };

  const observador = new ResizeObserver(medir);
  observador.observe(o.caja);
  medir();

  return {
    irA: (p) => {
      objetivo = Math.min(1, Math.max(0, p));
      if (!cuadro) cuadro = requestAnimationFrame(seguir);
    },
    destruir: () => {
      observador.disconnect();
      cancelAnimationFrame(cuadro);
    },
  };
}
