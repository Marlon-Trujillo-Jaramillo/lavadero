/**
 * Escena "El túnel" sin framework (spec 028, escena 2): un carro de perfil cruza el túnel de
 * lavado con el scroll. La cámara sigue al carro; el túnel pasa por detrás. La usan las landings
 * HTML (bundle IIFE de `npm run escenas`) y la web de cada lavadero.
 *
 * Para que no parezca hecha por IA (spec 028, escena 2.1): nada de destellos; el brillo es el
 * reflejo de las lámparas en la pintura y del carro en el piso mojado, la espuma va en grumos que
 * escurren, hay un cepillo de rodillo real, contorno a tinta y grano de papel.
 */
import {
  ALTO_ARCO,
  alturaCepillo,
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
/** Lámparas de tubo del techo: cada cuánto hay una y a qué altura. */
const LAMPARAS = 360;
const TECHO = -ALTO_ARCO - 70;
/** El cepillo de rodillo cuelga del arco de espuma, un poco después de las boquillas. */
const CEPILLO = { x: ESTACIONES[0] + 74, r: 38 };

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

/** Muro, techo con lámparas, rótulo y la parte trasera de los arcos. */
function pintarFondo(c: CanvasRenderingContext2D, desde: number, hasta: number, p: number, rotulo: string) {
  const muro = c.createLinearGradient(0, TECHO, 0, 0);
  muro.addColorStop(0, '#08232B');
  muro.addColorStop(1, C.muro);
  c.fillStyle = muro;
  c.fillRect(desde, TECHO - 400, hasta - desde, 400 - TECHO);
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

  // El nombre del lavadero, pintado a mano en la pared cada tanto.
  if (rotulo) {
    c.save();
    c.font = 'italic 500 64px "EB Garamond", Georgia, serif';
    c.textAlign = 'left';
    c.fillStyle = 'rgba(159,194,196,0.16)';
    const paso = 1400;
    for (let x = Math.floor((desde - 900) / paso) * paso + 1020; x < hasta; x += paso) {
      c.fillText(rotulo, x, -190);
    }
    c.restore();
  }

  // Techo: viga y lámparas de tubo.
  c.fillStyle = '#061C22';
  c.fillRect(desde, TECHO - 400, hasta - desde, 400);
  c.fillStyle = C.linea;
  c.fillRect(desde, TECHO, hasta - desde, 4);
  for (let x = Math.floor(desde / LAMPARAS) * LAMPARAS; x < hasta; x += LAMPARAS) {
    const halo = c.createRadialGradient(x, TECHO + 10, 0, x, TECHO + 10, 120);
    halo.addColorStop(0, 'rgba(214,244,246,0.16)');
    halo.addColorStop(1, 'rgba(214,244,246,0)');
    c.fillStyle = halo;
    c.fillRect(x - 120, TECHO, 240, 130);
    c.fillStyle = '#D6F4F6';
    c.fillRect(x - 46, TECHO + 6, 92, 6);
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
    c.fillStyle = C.linea;
    c.fillRect(x - 70, -ALTO_ARCO + 20, 140, 10);
    if (i === 3) {
      // Barra de luz: se enciende cuando llega el carro. Sin cono: la luz se ve en la pintura.
      const luz = 0.35 + 0.65 * cercania(x, p);
      c.fillStyle = `rgba(214,244,246,${luz})`;
      c.fillRect(x - 70, -ALTO_ARCO + 22, 140, 6);
    }
  });
}

/** Piso: el reflejo ya pintado se apaga hacia abajo, y encima van la guía y los rodillos. */
function pintarPiso(c: CanvasRenderingContext2D, desde: number, hasta: number, p: number) {
  const agua = c.createLinearGradient(0, 0, 0, 150);
  agua.addColorStop(0, 'rgba(7,33,42,0.72)');
  agua.addColorStop(1, 'rgba(7,33,42,1)');
  c.fillStyle = agua;
  c.fillRect(desde, 0, hasta - desde, 600);
  c.fillStyle = 'rgba(23,182,198,0.35)';
  c.fillRect(desde, 0, hasta - desde, 3);
  const giro = giroRueda(p) * 2;
  c.strokeStyle = 'rgba(159,194,196,0.3)';
  c.lineWidth = 2;
  for (let x = Math.floor(desde / 46) * 46; x < hasta; x += 46) {
    c.beginPath();
    circulo(c, x, 14, 9);
    c.moveTo(x, 14);
    c.lineTo(x + Math.cos(giro) * 9, 14 + Math.sin(giro) * 9);
    c.stroke();
  }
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
      const x = ESTACIONES[0] - 70 + ruido(i, 3) * 100;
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

function pintarCarro(c: CanvasRenderingContext2D, p: number, reflejo = false) {
  const cola = carroX(p);
  c.save();
  c.translate(cola, 0);

  if (!reflejo) {
  const sombra = c.createRadialGradient(LARGO / 2, 0, 10, LARGO / 2, 0, 300);
  sombra.addColorStop(0, 'rgba(0,0,0,0.45)');
  sombra.addColorStop(1, 'rgba(0,0,0,0)');
  c.fillStyle = sombra;
  c.fillRect(0, -20, LARGO, 40);
  }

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
  // Contorno a tinta: le quita el aire de vector plano.
  c.strokeStyle = 'rgba(3,26,32,0.85)';
  c.lineWidth = 3;
  c.lineJoin = 'round';
  carroceria(c);
  c.stroke();
  c.lineWidth = 2;
  ventanas(c);
  c.stroke();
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

  // Ya limpio: las lámparas del techo se reflejan en la pintura y corren mientras avanza.
  const primera = Math.floor((cola - 200) / LAMPARAS) * LAMPARAS;
  for (let lx = primera; lx < cola + LARGO + 200; lx += LAMPARAS) {
    // Sobre una superficie curva el reflejo se mueve más lento que la lámpara.
    const x = (lx - cola) * 0.82 + LARGO * 0.09;
    if (x < 20 || x > LARGO - 10) continue;
    const a = estadoDe(x / LARGO, p).brillo;
    if (a <= 0) continue;
    const y = techoDe(x) + 9;
    const g = c.createRadialGradient(x, y, 0, x, y, 46);
    g.addColorStop(0, `rgba(234,252,255,${0.55 * a})`);
    g.addColorStop(1, 'rgba(234,252,255,0)');
    c.fillStyle = g;
    c.beginPath();
    c.ellipse(x, y, 46, 7, Math.atan2(techoDe(x + 4) - techoDe(x - 4), 8), 0, Math.PI * 2);
    c.fill();
    c.fillStyle = `rgba(234,252,255,${0.22 * a})`;
    c.fillRect(x - 30, -101, 60, 3);
  }
  // Y una línea fina de luz en el hombro, de punta a punta de lo que ya está limpio.
  for (let x = 40; x < 500; x += 6) {
    const a = estadoDe(x / LARGO, p).brillo;
    if (a <= 0) continue;
    c.fillStyle = `rgba(234,252,255,${0.32 * a})`;
    c.fillRect(x, -103, 6, 1.6);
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

  // Gotas del enjuague, de tamaños distintos.
  for (const g of gotas) {
    const a = estadoDe(g.x / LARGO, p).mojado;
    if (a <= 0) continue;
    const t = g.r / 6;
    c.fillStyle = `rgba(200,240,246,${0.7 * a})`;
    c.beginPath();
    c.ellipse(g.x, g.y, 1.4 * t, 2.1 * t, 0, 0, Math.PI * 2);
    c.fill();
    c.fillStyle = `rgba(255,255,255,${0.85 * a})`;
    c.beginPath();
    circulo(c, g.x - 0.4 * t, g.y - 0.8 * t, 0.5 * t);
    c.fill();
  }

  // Espuma: una capa continua y abultada sobre el techo, y grumos irregulares en los lados.
  c.fillStyle = 'rgba(245,246,241,0.96)';
  for (let x = 34; x < 508; x += 7) {
    const a = estadoDe(x / LARGO, p).espuma;
    if (a <= 0) continue;
    c.globalAlpha = a;
    c.beginPath();
    circulo(c, x, techoDe(x) - 1 + ruido(x, 81) * 4, 7 + ruido(x, 82) * 8);
    c.fill();
  }
  for (let i = 0; i < espumas.length; i += 2) {
    const m = espumas[i]!;
    const a = estadoDe(m.x / LARGO, p).espuma;
    if (a <= 0) continue;
    c.globalAlpha = a;
    c.fillStyle = 'rgba(214,232,233,0.9)';
    c.beginPath();
    c.ellipse(m.x, m.y + m.r * 0.6, m.r * 0.22, m.r * (0.5 + 0.5 * ruido(i, 41)), 0, 0, Math.PI * 2);
    c.fill();
    c.fillStyle = 'rgba(245,246,241,0.95)';
    c.beginPath();
    for (let k = 0; k < 4; k++) {
      const ang = ruido(i, 42 + k) * Math.PI * 2;
      const d = m.r * 0.6 * ruido(i, 47 + k);
      circulo(c, m.x + Math.cos(ang) * d, m.y + Math.sin(ang) * d * 0.5, m.r * (0.4 + 0.45 * ruido(i, 52 + k)));
    }
    c.fill();
  }
  c.globalAlpha = 1;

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

  c.restore();
}

/** Cepillo de rodillo del arco de espuma: gira con el avance y sigue el techo del carro. */
function pintarCepillo(c: CanvasRenderingContext2D, p: number) {
  const { x, r } = CEPILLO;
  const y = alturaCepillo(x, p, r);
  const giro = giroRueda(p) * 1.6;
  c.strokeStyle = '#123F4B';
  c.lineWidth = 8;
  c.beginPath();
  c.moveTo(x, -ALTO_ARCO + 30);
  c.lineTo(x, y);
  c.stroke();
  c.fillStyle = 'rgba(12,110,130,0.55)';
  c.beginPath();
  circulo(c, x, y, r);
  c.fill();
  // Cerdas: trazos cortos alrededor del rodillo, de largo irregular.
  c.strokeStyle = 'rgba(159,194,196,0.75)';
  c.lineWidth = 2;
  c.beginPath();
  for (let k = 0; k < 28; k++) {
    const t = giro + (k * Math.PI * 2) / 28;
    const l = r * (0.55 + 0.45 * ruido(k, 61));
    c.moveTo(x + Math.cos(t) * r * 0.3, y + Math.sin(t) * r * 0.3);
    c.lineTo(x + Math.cos(t) * l, y + Math.sin(t) * l);
  }
  c.stroke();
  c.fillStyle = '#123F4B';
  c.beginPath();
  circulo(c, x, y, 7);
  c.fill();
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
  /** Nombre que va pintado en la pared del túnel (por ejemplo, el del lavadero). */
  rotulo?: string;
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

/** Un patrón de ruido fino (siempre el mismo) que da textura de papel. */
function crearGrano(c: CanvasRenderingContext2D): CanvasPattern | null {
  const lado = 160;
  const cv = document.createElement('canvas');
  cv.width = lado;
  cv.height = lado;
  const g = cv.getContext('2d');
  if (!g) return null;
  const img = g.createImageData(lado, lado);
  for (let i = 0; i < lado * lado; i++) {
    const v = ruido(i, 71) > 0.5 ? 255 : 0;
    img.data[i * 4] = v;
    img.data[i * 4 + 1] = v;
    img.data[i * 4 + 2] = v;
    img.data[i * 4 + 3] = Math.round(ruido(i, 73) * 14);
  }
  g.putImageData(img, 0, 0);
  return c.createPattern(cv, 'repeat');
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
  const grano = c ? crearGrano(c) : null;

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
    pintarFondo(c, desde, hasta, actual, o.rotulo ?? '');
    // El piso mojado refleja el carro, invertido y apagado.
    c.save();
    c.beginPath();
    c.rect(desde, 0, hasta - desde, 400);
    c.clip();
    c.scale(1, -1);
    pintarCarro(c, actual, true);
    c.restore();
    pintarPiso(c, desde, hasta, actual);
    pintarChorros(c, actual);
    pintarCarro(c, actual);
    pintarCepillo(c, actual);
    pintarCortinas(c, actual);
    // Grano de papel encima de todo, fijo en pantalla.
    if (grano) {
      c.setTransform(dpr, 0, 0, dpr, 0, 0);
      c.fillStyle = grano;
      c.fillRect(0, 0, w, h);
    }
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
