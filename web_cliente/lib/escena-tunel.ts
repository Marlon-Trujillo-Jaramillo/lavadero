/**
 * Escena "El túnel" sin framework (spec 028, escena 2): un carro de perfil cruza el túnel de
 * lavado con el scroll. La cámara sigue al carro; el túnel pasa por detrás. La usan las landings
 * HTML (bundle IIFE de `npm run escenas`) y, más adelante, la web del lavadero.
 */
import {
  ALTO_ARCO,
  ESTACIONES,
  LARGO,
  NOMBRES,
  RADIO_RUEDA,
  RUEDAS,
  carroX,
  cercania,
  crearManchas,
  estadoDe,
  giroRueda,
  ruido,
  techoDe,
} from './tunel';

export { capituloDe } from './tunel';

const C = {
  petrol: '#0A2A33',
  muro: '#0E3742',
  linea: '#1C4A56',
  piso: '#07212A',
  ocean: '#0C6E82',
  aqua: '#17B6C6',
  papel: '#F5F6F1',
  suave: '#9FC2C4',
};
/** Alto del mundo que debe caber en pantalla (techo del túnel al piso, más margen). */
const ALTO_VISTA = 380;

interface Encuadre {
  s: number;
  /** x en pantalla del centro del carro. */
  ax: number;
  /** y en pantalla del piso. */
  ay: number;
}

function encuadreDe(w: number, h: number): Encuadre {
  if (w >= 900) {
    return { s: Math.min((h * 0.6) / ALTO_VISTA, (w * 0.5) / (LARGO + 160)), ax: w * 0.66, ay: h * 0.72 };
  }
  // En el celular el piso va a media altura, sin bajar más que el ancho: si la caja crece
  // (reduced motion, con todo el texto debajo), el carro se queda arriba.
  return { s: Math.min((w * 0.86) / LARGO, (h * 0.4) / ALTO_VISTA), ax: w / 2, ay: Math.min(h * 0.5, w * 1.1) };
}

const espumas = crearManchas(11, 90);
const mugre = crearManchas(7, 46);
const gotas = crearManchas(23, 60);
const destellos = crearManchas(31, 7);

/** La silueta del carro, en coordenadas locales (cola en x = 0, piso en y = 0). */
function carroceria(c: CanvasRenderingContext2D) {
  const arco = Math.asin(14 / 54);
  c.beginPath();
  c.moveTo(30, -30);
  c.lineTo(30, -82);
  c.quadraticCurveTo(32, -106, 64, -110);
  c.lineTo(150, -114);
  c.bezierCurveTo(175, -118, 195, -160, 222, -174);
  c.quadraticCurveTo(232, -180, 250, -180);
  c.lineTo(318, -180);
  c.quadraticCurveTo(336, -180, 348, -170);
  c.bezierCurveTo(370, -150, 392, -126, 410, -120);
  c.lineTo(480, -112);
  c.quadraticCurveTo(504, -108, 510, -90);
  c.lineTo(512, -52);
  c.quadraticCurveTo(512, -32, 496, -30);
  c.lineTo(464, -30);
  c.arc(RUEDAS[1], -44, 54, arco, Math.PI - arco, true);
  c.lineTo(164, -30);
  c.arc(RUEDAS[0], -44, 54, arco, Math.PI - arco, true);
  c.closePath();
}

function ventanas(c: CanvasRenderingContext2D) {
  c.beginPath();
  c.moveTo(162, -118);
  c.bezierCurveTo(184, -122, 202, -158, 228, -170);
  c.quadraticCurveTo(238, -174, 254, -174);
  c.lineTo(316, -174);
  c.quadraticCurveTo(332, -174, 342, -165);
  c.bezierCurveTo(360, -148, 378, -130, 394, -122);
  c.closePath();
}

function circulo(c: CanvasRenderingContext2D, x: number, y: number, r: number) {
  c.moveTo(x + r, y);
  c.arc(x, y, r, 0, Math.PI * 2);
}

/** Muro, piso, rodillos y la parte trasera de los arcos. */
function pintarTunel(c: CanvasRenderingContext2D, desde: number, hasta: number, p: number) {
  const muro = c.createLinearGradient(0, -ALTO_ARCO - 60, 0, 0);
  muro.addColorStop(0, C.petrol);
  muro.addColorStop(1, C.muro);
  c.fillStyle = muro;
  c.fillRect(desde, -ALTO_ARCO - 400, hasta - desde, ALTO_ARCO + 400);
  // Juntas de las baldosas: se mueven con el túnel, así se lee que el carro avanza.
  c.strokeStyle = C.linea;
  c.lineWidth = 2;
  c.beginPath();
  for (let x = Math.floor(desde / 180) * 180; x < hasta; x += 180) {
    c.moveTo(x, -ALTO_ARCO + 40);
    c.lineTo(x, -8);
  }
  c.moveTo(desde, -120);
  c.lineTo(hasta, -120);
  c.stroke();

  c.fillStyle = C.piso;
  c.fillRect(desde, 0, hasta - desde, 600);
  c.fillStyle = 'rgba(23,182,198,0.35)';
  c.fillRect(desde, 0, hasta - desde, 3);
  // Rodillos del transportador.
  const giro = giroRueda(p) * 2;
  c.strokeStyle = 'rgba(159,194,196,0.35)';
  c.lineWidth = 2;
  for (let x = Math.floor(desde / 46) * 46; x < hasta; x += 46) {
    c.beginPath();
    circulo(c, x, 14, 9);
    c.moveTo(x, 14);
    c.lineTo(x + Math.cos(giro) * 9, 14 + Math.sin(giro) * 9);
    c.stroke();
  }

  ESTACIONES.forEach((x, i) => {
    if (x + 200 < desde || x - 200 > hasta) return;
    c.fillStyle = '#123F4B';
    c.fillRect(x - 11, -ALTO_ARCO, 22, ALTO_ARCO);
    c.fillStyle = '#16495A';
    c.fillRect(x - 96, -ALTO_ARCO - 14, 192, 30);
    c.fillStyle = C.suave;
    c.font = '600 15px ui-sans-serif, system-ui, sans-serif';
    c.textAlign = 'center';
    c.fillText(NOMBRES[i]!.toUpperCase(), x, -ALTO_ARCO + 6);
    // Barra de boquillas.
    c.fillStyle = C.linea;
    c.fillRect(x - 70, -ALTO_ARCO + 20, 140, 10);
    if (i === 3) {
      const luz = 0.1 + 0.25 * cercania(x, p);
      const cono = c.createLinearGradient(0, -ALTO_ARCO + 30, 0, 0);
      cono.addColorStop(0, `rgba(23,182,198,${luz})`);
      cono.addColorStop(1, 'rgba(23,182,198,0)');
      c.fillStyle = cono;
      c.beginPath();
      c.moveTo(x - 60, -ALTO_ARCO + 30);
      c.lineTo(x + 60, -ALTO_ARCO + 30);
      c.lineTo(x + 130, 0);
      c.lineTo(x - 130, 0);
      c.closePath();
      c.fill();
      c.fillStyle = C.aqua;
      c.fillRect(x - 70, -ALTO_ARCO + 20, 140, 10);
    }
  });
}

/** Lo que cae de los arcos: espuma y agua, hasta el techo del carro o el piso. */
function pintarChorros(c: CanvasRenderingContext2D, p: number) {
  const cola = carroX(p);
  const piso = (x: number) => Math.min(0, techoDe(x - cola));
  const arriba = -ALTO_ARCO + 30;

  const espuma = cercania(ESTACIONES[0], p);
  if (espuma > 0) {
    c.fillStyle = `rgba(245,246,241,${0.85 * espuma})`;
    c.beginPath();
    for (let i = 0; i < 44; i++) {
      const x = ESTACIONES[0] - 64 + ruido(i, 3) * 128;
      const f = (ruido(i, 4) + cola / 170) % 1;
      circulo(c, x, arriba + (piso(x) - arriba) * f, 3 + ruido(i, 5) * 6);
    }
    c.fill();
  }

  const agua = cercania(ESTACIONES[1], p);
  if (agua > 0) {
    c.strokeStyle = `rgba(23,182,198,${0.6 * agua})`;
    c.lineWidth = 3;
    c.beginPath();
    for (let i = 0; i < 7; i++) {
      const x0 = ESTACIONES[1] - 54 + i * 18;
      const x1 = x0 + (i - 3) * 10;
      c.moveTo(x0, arriba);
      c.lineTo(x1, piso(x1));
    }
    c.stroke();
    c.fillStyle = `rgba(234,244,240,${0.5 * agua})`;
    c.beginPath();
    for (let i = 0; i < 40; i++) {
      const x = ESTACIONES[1] - 80 + ruido(i, 6) * 160;
      const f = (ruido(i, 7) + cola / 60) % 1;
      circulo(c, x, piso(x) - 6 - f * 40, 1.5 + ruido(i, 8) * 2);
    }
    c.fill();
  }
}

function pintarCarro(c: CanvasRenderingContext2D, p: number) {
  const cola = carroX(p);
  c.save();
  c.translate(cola, 0);

  const sombra = c.createRadialGradient(LARGO / 2, 0, 10, LARGO / 2, 0, 300);
  sombra.addColorStop(0, 'rgba(0,0,0,0.45)');
  sombra.addColorStop(1, 'rgba(0,0,0,0)');
  c.fillStyle = sombra;
  c.fillRect(0, -20, LARGO, 40);

  // Carrocería.
  const pintura = c.createLinearGradient(0, -180, 0, -30);
  pintura.addColorStop(0, '#1A97AC');
  pintura.addColorStop(0.45, C.ocean);
  pintura.addColorStop(1, '#074552');
  c.fillStyle = pintura;
  carroceria(c);
  c.fill();
  const vidrio = c.createLinearGradient(160, -174, 394, -118);
  vidrio.addColorStop(0, '#0B2F39');
  vidrio.addColorStop(0.55, '#164C59');
  vidrio.addColorStop(1, '#0B2F39');
  c.fillStyle = vidrio;
  ventanas(c);
  c.fill();
  // Parante, puertas, manija, espejo, luces.
  c.fillStyle = '#085766';
  c.fillRect(282, -176, 9, 58);
  c.strokeStyle = 'rgba(4,40,48,0.7)';
  c.lineWidth = 2;
  c.beginPath();
  c.moveTo(286, -116);
  c.lineTo(286, -36);
  c.moveTo(166, -112);
  c.lineTo(166, -60);
  c.moveTo(404, -118);
  c.lineTo(404, -88);
  c.moveTo(40, -70);
  c.lineTo(508, -70);
  c.stroke();
  c.fillStyle = '#063C47';
  c.fillRect(300, -104, 26, 6);
  c.fillRect(200, -104, 26, 6);
  c.beginPath();
  c.ellipse(392, -126, 14, 8, -0.3, 0, Math.PI * 2);
  c.fill();
  c.fillStyle = '#E7F7F8';
  c.beginPath();
  c.ellipse(500, -92, 9, 7, 0, 0, Math.PI * 2);
  c.fill();
  c.fillStyle = '#C77F27';
  c.fillRect(30, -92, 10, 18);

  // Lo que cambia con el lavado, recortado a la carrocería.
  c.save();
  carroceria(c);
  c.clip();
  c.fillStyle = 'rgba(122,92,52,0.55)';
  for (const m of mugre) {
    const a = estadoDe(m.x / LARGO, p).sucio;
    if (a <= 0) continue;
    c.globalAlpha = a;
    c.beginPath();
    c.ellipse(m.x, m.y, m.r * 1.6, m.r, 0, 0, Math.PI * 2);
    c.fill();
  }
  c.globalAlpha = 1;
  const barro = c.createLinearGradient(0, -70, 0, -30);
  barro.addColorStop(0, 'rgba(110,82,46,0)');
  barro.addColorStop(1, 'rgba(110,82,46,0.6)');
  c.fillStyle = barro;
  for (let x = 0; x < LARGO; x += 8) {
    const a = estadoDe((x + 4) / LARGO, p).sucio;
    if (a <= 0) continue;
    c.globalAlpha = a;
    c.fillRect(x, -70, 8, 40);
  }
  c.globalAlpha = 1;

  // Ya limpio: un reflejo largo sobre la línea de cintura.
  for (let x = 0; x < LARGO; x += 8) {
    const a = estadoDe((x + 4) / LARGO, p).brillo;
    if (a <= 0) continue;
    c.fillStyle = `rgba(234,244,240,${0.3 * a})`;
    c.fillRect(x, -104, 8, 5);
    c.fillStyle = `rgba(234,244,240,${0.12 * a})`;
    c.fillRect(x, -96, 8, 14);
  }
  // La luz del último arco barre la carrocería.
  const bx = ESTACIONES[3] - cola;
  if (bx > -60 && bx < LARGO + 60) {
    const banda = c.createLinearGradient(bx - 50, 0, bx + 50, 0);
    banda.addColorStop(0, 'rgba(234,252,255,0)');
    banda.addColorStop(0.5, 'rgba(234,252,255,0.55)');
    banda.addColorStop(1, 'rgba(234,252,255,0)');
    c.fillStyle = banda;
    c.fillRect(bx - 50, -190, 100, 170);
  }
  c.restore();

  // Gotas del enjuague.
  for (const g of gotas) {
    const a = estadoDe(g.x / LARGO, p).mojado;
    if (a <= 0) continue;
    const y = g.y;
    c.fillStyle = `rgba(200,240,246,${0.75 * a})`;
    c.beginPath();
    c.ellipse(g.x, y, 2.6, 3.8, 0, 0, Math.PI * 2);
    c.fill();
    c.fillStyle = `rgba(255,255,255,${0.9 * a})`;
    c.beginPath();
    circulo(c, g.x - 0.8, y - 1.4, 1);
    c.fill();
  }

  // Espuma: sobre la carrocería y amontonada en el techo.
  for (let i = 0; i < espumas.length; i++) {
    const m = espumas[i]!;
    const a = estadoDe(m.x / LARGO, p).espuma;
    if (a <= 0) continue;
    const y = i % 3 === 0 ? techoDe(m.x) - 2 : m.y;
    c.fillStyle = `rgba(245,246,241,${0.95 * a})`;
    c.beginPath();
    circulo(c, m.x, y, m.r * 1.3);
    c.fill();
    c.strokeStyle = `rgba(159,194,196,${0.6 * a})`;
    c.lineWidth = 1;
    c.stroke();
  }

  // Ruedas: giran con la distancia recorrida.
  const giro = giroRueda(p);
  for (const x of RUEDAS) {
    c.fillStyle = '#061C22';
    c.beginPath();
    circulo(c, x, -RADIO_RUEDA, RADIO_RUEDA);
    c.fill();
    c.fillStyle = '#7FA8AC';
    c.beginPath();
    circulo(c, x, -RADIO_RUEDA, 26);
    c.fill();
    c.strokeStyle = '#2C5560';
    c.lineWidth = 5;
    c.beginPath();
    for (let k = 0; k < 5; k++) {
      const t = giro + (k * Math.PI * 2) / 5;
      c.moveTo(x, -RADIO_RUEDA);
      c.lineTo(x + Math.cos(t) * 24, -RADIO_RUEDA + Math.sin(t) * 24);
    }
    c.stroke();
    c.fillStyle = '#2C5560';
    c.beginPath();
    circulo(c, x, -RADIO_RUEDA, 6);
    c.fill();
  }

  // Destellos del brillo final.
  c.fillStyle = 'rgba(255,255,255,0.95)';
  destellos.forEach((d, i) => {
    const a = estadoDe(d.x / LARGO, p).brillo;
    if (a <= 0) return;
    const r = a * (5 + d.r * 0.6);
    const y = i % 2 ? techoDe(d.x) + 6 : d.y;
    c.beginPath();
    c.moveTo(d.x, y - r * 2);
    c.quadraticCurveTo(d.x, y, d.x + r * 2, y);
    c.quadraticCurveTo(d.x, y, d.x, y + r * 2);
    c.quadraticCurveTo(d.x, y, d.x - r * 2, y);
    c.quadraticCurveTo(d.x, y, d.x, y - r * 2);
    c.fill();
  });
  c.restore();
}

/** Cortinas de microfibra del secado: cuelgan delante del carro y se arrastran sobre él. */
function pintarCortinas(c: CanvasRenderingContext2D, p: number) {
  const x0 = ESTACIONES[2];
  const cola = carroX(p);
  const arriba = -ALTO_ARCO + 30;
  c.lineCap = 'butt';
  for (let k = 0; k < 9; k++) {
    const x = x0 - 64 + k * 16;
    const local = x - cola;
    const techo = techoDe(local);
    // Después de que pasa el carro, la tira sigue un poco inclinada y se va quedando quieta.
    const pasado = local < 0 ? Math.max(0, 1 + local / 220) : 0;
    let fin: [number, number];
    let ctrl: [number, number];
    if (techo < 0) {
      fin = [x + 34, techo + 3];
      ctrl = [x, techo - 30];
    } else {
      const lado = 26 * pasado;
      fin = [x + lado, -26];
      ctrl = [x + lado * 0.3, -150];
    }
    c.strokeStyle = k % 2 ? 'rgba(23,182,198,0.62)' : 'rgba(159,194,196,0.55)';
    c.lineWidth = 11;
    c.beginPath();
    c.moveTo(x, arriba);
    c.quadraticCurveTo(ctrl[0], ctrl[1], fin[0], fin[1]);
    c.stroke();
  }
}

export interface OpcionesTunel {
  /** Caja que define el tamaño de la escena (el canvas la llena). */
  caja: HTMLElement;
  lienzo: HTMLCanvasElement;
  /** Progreso con el que arranca, sin animar (por defecto 0). */
  progresoInicial?: number;
  /** Recibe el progreso suavizado en cada cuadro. */
  alCambiar?: (p: number) => void;
}

export interface Tunel {
  /** Nuevo progreso objetivo (0..1); la escena lo persigue con inercia. */
  irA: (p: number) => void;
  destruir: () => void;
}

export function montarTunel(o: OpcionesTunel): Tunel {
  const c = o.lienzo.getContext('2d');
  let w = 0;
  let h = 0;
  let e: Encuadre = { s: 1, ax: 0, ay: 0 };
  let dpr = 1;
  let objetivo = o.progresoInicial ?? 0;
  let actual = objetivo;
  let cuadro = 0;

  const dibujar = () => {
    if (!c || !w) return;
    const camara = carroX(actual) + LARGO / 2;
    const desde = camara - e.ax / e.s - 20;
    const hasta = camara + (w - e.ax) / e.s + 20;
    c.setTransform(dpr, 0, 0, dpr, 0, 0);
    c.fillStyle = C.petrol;
    c.fillRect(0, 0, w, h);
    c.setTransform(e.s * dpr, 0, 0, e.s * dpr, (e.ax - camara * e.s) * dpr, e.ay * dpr);
    c.lineCap = 'round';
    pintarTunel(c, desde, hasta, actual);
    pintarChorros(c, actual);
    pintarCarro(c, actual);
    pintarCortinas(c, actual);
    o.alCambiar?.(actual);
  };

  // El progreso persigue al objetivo con inercia, como en la escena del oficio.
  const seguir = () => {
    const d = objetivo - actual;
    actual = Math.abs(d) < 0.0004 ? objetivo : actual + d * 0.12;
    dibujar();
    cuadro = actual === objetivo ? 0 : requestAnimationFrame(seguir);
  };

  const medir = () => {
    w = o.caja.clientWidth;
    h = o.caja.clientHeight;
    if (!w || !h) return;
    dpr = Math.min(2, window.devicePixelRatio || 1);
    e = encuadreDe(w, h);
    o.lienzo.width = Math.round(w * dpr);
    o.lienzo.height = Math.round(h * dpr);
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
