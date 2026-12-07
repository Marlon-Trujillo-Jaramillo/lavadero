/**
 * Escena "El mostrador" sin framework (spec 028, escena 4): en una tienda de barrio cuatro
 * productos pasan por el lector, el tiquete se imprime renglón a renglón y la existencia de la
 * estantería baja. La usa la landing de OmniBiz (bundle IIFE de `npm run escenas`).
 *
 * Para que no parezca hecha por IA (spec 028, escena 2.1): contorno a tinta, grano de papel, el
 * nombre de la tienda pintado en la pared, el producto reflejado en el vidrio del lector, papel
 * térmico con tinta despareja y un círculo a lápiz rojo. Nada de destellos ni conos de luz.
 */
import { crearGrano } from './grano';
import {
  ANCHO_TIQUETE,
  BAJO,
  PRODUCTOS,
  X_LECTOR,
  avanceTiquete,
  existencia,
  laser,
  momentoEscaneo,
  pesos,
  productoX,
  rasgado,
  renglones,
  totalDe,
  tramo,
} from './mostrador';
import { ruido } from './tunel';

export { capituloDe, pesos, totalDe } from './mostrador';

const C = {
  pared: '#EEEBFD',
  paredBaja: '#E4E0FA',
  tinta: '#1D1B2E',
  lav: '#C9C2F7',
  lavDeep: '#5246C2',
  lavInk: '#2E2470',
  menta: '#B4EBD3',
  papel: '#FFFFFF',
  termico: '#FBFAF6',
  vidrio: '#2B2840',
  rojo: '#E0313F',
  lapiz: '#C23A2F',
  aviso: '#8F5A00',
  kraft: '#C9A47E',
  corteza: '#D99A5B',
  miga: '#F2D7A8',
  panela: '#94561F',
};
const MONO = 'ui-monospace, "SF Mono", Menlo, Consolas, monospace';
const LETRA = '"Schibsted Grotesk", system-ui, sans-serif';

/** Mundo visible en escritorio (x) y alto total (y de -ARRIBA a ABAJO). */
const MUNDO = { desde: -20, hasta: 1310 };
const ARRIBA = 560;
const ABAJO = 250;
/** En el celular se recorta desde aquí: el lector, el empaque y la caja. */
const DESDE_CELULAR = 410;

/** Donde se apoyan los productos (el mostrador se ve un poco desde arriba). */
const APOYO = -22;
const FONDO_MOSTRADOR = -46;
const TABLAS = [-336, -180] as const;
/** Estantería: producto, tabla y x donde empieza su grupo. Pan y leche quedan del lado del lector. */
const GRUPOS = [
  { i: 0, tabla: 0, x: 96 },
  { i: 1, tabla: 0, x: 430 },
  { i: 3, tabla: 1, x: 96 },
  { i: 2, tabla: 1, x: 430 },
] as const;
const IMPRESORA = { x: 1132, ancho: 170, ranura: -128 };
const RENGLON = 17;
const PANTALLA = { x: 966, y: -322, w: 150, h: 84 };

interface Encuadre {
  s: number;
  /** x en pantalla del x = 0 del mundo. */
  ax: number;
  /** y en pantalla de la superficie del mostrador. */
  ay: number;
}

function encuadreDe(w: number, h: number): Encuadre {
  const alto = ARRIBA + ABAJO;
  if (w >= 900) {
    const ancho = MUNDO.hasta - MUNDO.desde;
    const s = Math.min((w * 0.6) / ancho, (h * 0.84) / alto);
    return { s, ax: w - w * 0.02 - MUNDO.hasta * s, ay: (h - alto * s) / 2 + ARRIBA * s };
  }
  const ancho = MUNDO.hasta - DESDE_CELULAR;
  const s = Math.min((w * 0.98) / ancho, (h * 0.5) / alto);
  return { s, ax: (w - ancho * s) / 2 - DESDE_CELULAR * s, ay: 20 + ARRIBA * s };
}

function tinta(c: CanvasRenderingContext2D, ancho = 3) {
  c.strokeStyle = C.tinta;
  c.lineWidth = ancho;
  c.stroke();
}

function caja(c: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r = 4) {
  c.beginPath();
  c.roundRect(x, y, w, h, r);
}

/** Código de barras: barras de anchos distintos, siempre las mismas para la misma semilla. */
function barras(c: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, semilla: number) {
  c.fillStyle = C.papel;
  c.fillRect(x, y, w, h);
  c.fillStyle = C.tinta;
  let bx = x + 3;
  for (let k = 0; bx < x + w - 4; k++) {
    const ancho = 1 + Math.floor(ruido(k, semilla) * 3);
    if (k % 2 === 0) c.fillRect(bx, y + 2, ancho, h - 4);
    bx += ancho + 1;
  }
}

/** Alto de cada producto y la y (local) de su código de barras, para la línea roja. */
const FORMA = [
  { w: 80, h: 120, barra: -34 },
  { w: 66, h: 128, barra: -26 },
  { w: 128, h: 58, barra: -20 },
  { w: 86, h: 50, barra: -22 },
] as const;

function cafe(c: CanvasRenderingContext2D) {
  c.beginPath();
  c.moveTo(-38, 0);
  c.quadraticCurveTo(-42, -60, -36, -104);
  c.lineTo(36, -104);
  c.quadraticCurveTo(42, -60, 38, 0);
  c.closePath();
  c.fillStyle = C.kraft;
  c.fill();
  tinta(c);
  // Borde doblado y engrapado arriba.
  caja(c, -38, -120, 76, 17, 2);
  c.fillStyle = '#B88F66';
  c.fill();
  tinta(c, 2.5);
  c.beginPath();
  for (let x = -30; x <= 30; x += 6) {
    c.moveTo(x, -117);
    c.lineTo(x, -106);
  }
  c.strokeStyle = 'rgba(29,27,46,0.45)';
  c.lineWidth = 1.2;
  c.stroke();
  c.fillStyle = C.lavDeep;
  c.fillRect(-36, -86, 72, 26);
  c.fillStyle = C.papel;
  c.font = `800 17px ${LETRA}`;
  c.textAlign = 'center';
  c.fillText('CAFÉ', 0, -67);
  barras(c, -22, -44, 34, 18, 1);
}

function leche(c: CanvasRenderingContext2D) {
  c.beginPath();
  c.moveTo(-33, 0);
  c.lineTo(-33, -100);
  c.lineTo(-22, -120);
  c.lineTo(22, -120);
  c.lineTo(33, -100);
  c.lineTo(33, 0);
  c.closePath();
  c.fillStyle = C.papel;
  c.fill();
  tinta(c);
  caja(c, -22, -129, 44, 9, 1);
  c.fillStyle = C.papel;
  c.fill();
  tinta(c, 2.5);
  c.beginPath();
  c.moveTo(-33, -100);
  c.lineTo(33, -100);
  tinta(c, 2);
  c.fillStyle = C.menta;
  c.fillRect(-31, -82, 62, 30);
  c.fillStyle = C.tinta;
  c.font = `800 14px ${LETRA}`;
  c.textAlign = 'center';
  c.fillText('LECHE', 0, -62);
  barras(c, -18, -36, 32, 18, 2);
}

function pan(c: CanvasRenderingContext2D) {
  // La hogaza, con las tajadas marcadas.
  caja(c, -60, -56, 112, 56, 22);
  c.fillStyle = C.corteza;
  c.fill();
  c.beginPath();
  for (let x = -40; x <= 36; x += 13) {
    c.moveTo(x, -50);
    c.quadraticCurveTo(x + 4, -28, x, -6);
  }
  c.strokeStyle = 'rgba(29,27,46,0.32)';
  c.lineWidth = 1.5;
  c.stroke();
  // La bolsa: un velo encima, más larga que el pan, amarrada a la derecha.
  c.beginPath();
  c.moveTo(-64, -4);
  c.quadraticCurveTo(-68, -58, -40, -60);
  c.lineTo(52, -60);
  c.quadraticCurveTo(58, -46, 64, -30);
  c.lineTo(76, -40);
  c.lineTo(74, -16);
  c.lineTo(62, -24);
  c.quadraticCurveTo(58, -4, 40, 0);
  c.lineTo(-56, 0);
  c.closePath();
  c.fillStyle = 'rgba(255,255,255,0.32)';
  c.fill();
  tinta(c);
  c.beginPath();
  c.moveTo(-44, -52);
  c.quadraticCurveTo(-10, -56, 24, -53);
  c.strokeStyle = 'rgba(255,255,255,0.8)';
  c.lineWidth = 3;
  c.stroke();
  barras(c, -12, -28, 34, 16, 3);
}

function panela(c: CanvasRenderingContext2D) {
  c.beginPath();
  c.moveTo(-43, 0);
  c.lineTo(-36, -50);
  c.lineTo(36, -50);
  c.lineTo(43, 0);
  c.closePath();
  c.fillStyle = C.panela;
  c.fill();
  tinta(c);
  // Papel de envolver con el nombre.
  c.fillStyle = C.termico;
  c.fillRect(-40, -34, 80, 24);
  c.beginPath();
  c.rect(-40, -34, 80, 24);
  tinta(c, 2);
  c.fillStyle = C.tinta;
  c.font = `800 10px ${LETRA}`;
  c.textAlign = 'left';
  c.fillText('PANELA', -36, -18);
  barras(c, 12, -31, 25, 18, 4);
}

const DIBUJOS = [cafe, leche, pan, panela] as const;

/** Un producto con su sombra de contacto, apoyado en (x, y). */
function producto(c: CanvasRenderingContext2D, i: number, x: number, y: number, escala = 1) {
  c.save();
  c.translate(x, y);
  c.scale(escala, escala);
  c.beginPath();
  c.ellipse(0, 2, FORMA[i]!.w * 0.55, 5, 0, 0, Math.PI * 2);
  c.fillStyle = 'rgba(29,27,46,0.12)';
  c.fill();
  c.lineJoin = 'round';
  DIBUJOS[i]!(c);
  c.restore();
}

/** Pared, nombre pintado a mano y estantería con sus rótulos de existencias. */
function pintarFondo(c: CanvasRenderingContext2D, p: number, rotulo: string) {
  const pared = c.createLinearGradient(0, -ARRIBA, 0, 0);
  pared.addColorStop(0, C.pared);
  pared.addColorStop(1, C.paredBaja);
  c.fillStyle = pared;
  c.fillRect(MUNDO.desde - 3000, -ARRIBA - 3000, MUNDO.hasta - MUNDO.desde + 6000, ARRIBA + 3000);

  if (rotulo) {
    c.save();
    c.translate(70, -436);
    c.rotate(-0.018);
    c.font = `900 62px ${LETRA}`;
    c.textAlign = 'left';
    // Pintura a brocha: una segunda mano corrida que no cubre igual.
    c.fillStyle = 'rgba(82,70,194,0.28)';
    c.fillText(rotulo, 2.5, 2);
    c.fillStyle = 'rgba(82,70,194,0.82)';
    c.fillText(rotulo, 0, 0);
    const largo = c.measureText(rotulo).width;
    c.beginPath();
    c.moveTo(4, 22);
    c.bezierCurveTo(largo * 0.3, 16, largo * 0.7, 28, largo - 10, 18);
    c.strokeStyle = 'rgba(82,70,194,0.55)';
    c.lineWidth = 6;
    c.lineCap = 'round';
    c.stroke();
    c.restore();
  }

  // Estantería: dos tablas con sus soportes.
  for (const y of TABLAS) {
    caja(c, 60, y, 720, 14, 2);
    c.fillStyle = C.papel;
    c.fill();
    tinta(c, 2.5);
    for (const x of [90, 750]) {
      c.beginPath();
      c.moveTo(x, y + 14);
      c.lineTo(x, y + 40);
      c.lineTo(x + (x < 400 ? 22 : -22), y + 14);
      tinta(c, 2.5);
    }
  }

  for (const g of GRUPOS) {
    const y = TABLAS[g.tabla];
    const quedan = existencia(g.i, p);
    const unidades = Math.min(4, quedan);
    const paso = FORMA[g.i]!.w * 0.62 + 10;
    for (let k = unidades - 1; k >= 0; k--) producto(c, g.i, g.x + 34 + k * paso, y, 0.6);
    pintarRotulo(c, g.i, g.x + 6, y + 22, quedan, p);
  }
}

/** Rótulo de papel en el borde de la tabla: nombre y existencia; el pan bajo lleva su círculo. */
function pintarRotulo(c: CanvasRenderingContext2D, i: number, x: number, y: number, quedan: number, p: number) {
  const bajo = quedan <= BAJO;
  const texto = `${PRODUCTOS[i]!.tiquete.split(' ')[0]} · ${quedan}${bajo ? ' BAJO' : ''}`;
  c.font = `600 15px ${MONO}`;
  const w = c.measureText(texto).width + 20;
  c.save();
  c.translate(x, y);
  c.rotate((ruido(i, 9) - 0.5) * 0.05);
  c.fillStyle = C.termico;
  c.fillRect(0, 0, w, 26);
  c.beginPath();
  c.rect(0, 0, w, 26);
  tinta(c, 1.5);
  c.fillStyle = bajo ? C.aviso : C.tinta;
  c.textAlign = 'left';
  c.fillText(texto, 10, 18);
  if (bajo) {
    // Círculo a lápiz rojo, trazado con el scroll después de vender el pan.
    const trazo = tramo(p, momentoEscaneo(i) + 0.01, momentoEscaneo(i) + 0.07);
    if (trazo > 0) {
      c.beginPath();
      for (let k = 0; k <= 40; k++) {
        const a = -0.6 + (k / 40) * Math.PI * 2.15;
        const r = 1 + (ruido(k, 31) - 0.5) * 0.06;
        const px = w / 2 + Math.cos(a) * (w / 2 + 12) * r;
        const py = 13 + Math.sin(a) * 24 * r;
        if (k === 0) c.moveTo(px, py);
        else c.lineTo(px, py);
      }
      const largo = Math.PI * (w + 48) * 1.1;
      c.setLineDash([largo * trazo, largo]);
      c.strokeStyle = C.lapiz;
      c.lineWidth = 2.2;
      c.lineJoin = 'round';
      c.stroke();
      c.setLineDash([]);
    }
  }
  c.restore();
}

/** El mostrador: superficie vista desde arriba, canto y frente de tablas. */
function pintarMostrador(c: CanvasRenderingContext2D) {
  // Más ancho y más hondo que cualquier pantalla: el mostrador llega a los bordes.
  const desde = MUNDO.desde - 3000;
  const ancho = MUNDO.hasta - MUNDO.desde + 6000;
  c.fillStyle = '#F7F6FB';
  c.fillRect(desde, FONDO_MOSTRADOR, ancho, -FONDO_MOSTRADOR);
  // Reflejo largo de la luz del local sobre la fórmica.
  c.fillStyle = 'rgba(255,255,255,0.9)';
  c.fillRect(desde, FONDO_MOSTRADOR + 8, ancho, 5);
  c.fillStyle = C.papel;
  c.fillRect(desde, 0, ancho, 16);
  c.beginPath();
  c.moveTo(desde, FONDO_MOSTRADOR);
  c.lineTo(desde + ancho, FONDO_MOSTRADOR);
  c.moveTo(desde, 0);
  c.lineTo(desde + ancho, 0);
  c.moveTo(desde, 16);
  c.lineTo(desde + ancho, 16);
  tinta(c, 2.5);
  c.fillStyle = C.lav;
  c.fillRect(desde, 16, ancho, 3000);
  c.fillStyle = 'rgba(46,36,112,0.12)';
  c.fillRect(desde, 16, ancho, 14);
  c.beginPath();
  for (let x = Math.floor(desde / 118) * 118; x < desde + ancho; x += 118) {
    c.moveTo(x, 30);
    c.lineTo(x, 3000);
  }
  c.strokeStyle = 'rgba(46,36,112,0.22)';
  c.lineWidth = 2;
  c.stroke();
}

/** Vidrio del lector en el mostrador y la torre de atrás. */
function pintarLector(c: CanvasRenderingContext2D, p: number) {
  const encendido = Math.max(...PRODUCTOS.map((_, i) => laser(i, p)));
  // Torre del lector, detrás del vidrio.
  caja(c, X_LECTOR + 78, -178, 38, 140, 6);
  c.fillStyle = '#3A3656';
  c.fill();
  tinta(c, 2.5);
  caja(c, X_LECTOR + 84, -150, 10, 70, 3);
  c.fillStyle = `rgba(224,49,63,${0.35 + encendido * 0.65})`;
  c.fill();

  const x0 = X_LECTOR - 72;
  caja(c, x0, FONDO_MOSTRADOR + 6, 144, 34, 3);
  c.fillStyle = C.vidrio;
  c.fill();
  tinta(c, 2.5);
  c.save();
  c.clip();
  // El producto que pasa se refleja, invertido y apagado, en el vidrio.
  c.globalAlpha = 0.28;
  PRODUCTOS.forEach((_, i) => {
    const x = productoX(i, p);
    if (Math.abs(x - X_LECTOR) > 150) return;
    c.save();
    c.translate(0, APOYO * 2 + 10);
    c.scale(1, -1);
    producto(c, i, x, APOYO, 1);
    c.restore();
  });
  c.globalAlpha = 1;
  // Raya de luz del vidrio, quieta.
  c.beginPath();
  c.moveTo(x0 + 18, FONDO_MOSTRADOR + 38);
  c.lineTo(x0 + 44, FONDO_MOSTRADOR + 6);
  c.strokeStyle = 'rgba(255,255,255,0.18)';
  c.lineWidth = 7;
  c.stroke();
  if (encendido > 0) {
    // La línea roja en el vidrio: dos trazos finos que se cruzan, sin halo.
    c.beginPath();
    c.moveTo(x0, FONDO_MOSTRADOR + 14);
    c.lineTo(x0 + 144, FONDO_MOSTRADOR + 30);
    c.moveTo(x0, FONDO_MOSTRADOR + 30);
    c.lineTo(x0 + 144, FONDO_MOSTRADOR + 14);
    c.strokeStyle = `rgba(224,49,63,${encendido})`;
    c.lineWidth = 1.6;
    c.stroke();
  }
  c.restore();
}

function pintarLaser(c: CanvasRenderingContext2D, p: number) {
  PRODUCTOS.forEach((_, i) => {
    const l = laser(i, p);
    if (!l) return;
    const x = productoX(i, p);
    const y = APOYO + FORMA[i]!.barra + 6;
    const medio = FORMA[i]!.w / 2 + 6;
    c.beginPath();
    c.moveTo(x - medio, y);
    c.lineTo(x + medio, y);
    c.strokeStyle = `rgba(224,49,63,${l})`;
    c.lineWidth = 2;
    c.stroke();
    c.beginPath();
    c.moveTo(x - medio + 8, y + 2.5);
    c.lineTo(x + medio - 14, y + 2.5);
    c.strokeStyle = `rgba(224,49,63,${l * 0.35})`;
    c.lineWidth = 1;
    c.stroke();
  });
}

function nubeTachada(c: CanvasRenderingContext2D, x: number, y: number) {
  c.beginPath();
  c.moveTo(x - 12, y + 6);
  c.arc(x - 9, y + 1, 5, Math.PI * 0.5, Math.PI * 1.4);
  c.arc(x - 1, y - 3, 7, Math.PI * 1.1, Math.PI * 1.9);
  c.arc(x + 8, y + 1, 5, Math.PI * 1.5, Math.PI * 0.5);
  c.closePath();
  c.moveTo(x - 13, y - 9);
  c.lineTo(x + 13, y + 11);
  c.strokeStyle = C.menta;
  c.lineWidth = 2;
  c.stroke();
}

/** Pantallita de la caja: total acumulado y la nube tachada (sin señal). */
function pintarPantalla(c: CanvasRenderingContext2D, p: number) {
  c.beginPath();
  c.moveTo(PANTALLA.x + PANTALLA.w / 2, PANTALLA.y + PANTALLA.h);
  c.lineTo(PANTALLA.x + PANTALLA.w / 2, FONDO_MOSTRADOR + 4);
  tinta(c, 6);
  caja(c, PANTALLA.x, PANTALLA.y, PANTALLA.w, PANTALLA.h, 8);
  c.fillStyle = C.lavInk;
  c.fill();
  tinta(c, 3);
  nubeTachada(c, PANTALLA.x + 22, PANTALLA.y + 22);
  c.fillStyle = C.menta;
  c.font = `600 12px ${MONO}`;
  c.textAlign = 'left';
  c.fillText('sin señal', PANTALLA.x + 42, PANTALLA.y + 27);
  c.font = `700 26px ${MONO}`;
  c.textAlign = 'right';
  c.fillText(pesos(totalDe(p)), PANTALLA.x + PANTALLA.w - 14, PANTALLA.y + 66);
}

/** Impresora térmica y el tiquete que sube renglón a renglón. */
function pintarImpresora(c: CanvasRenderingContext2D, p: number, lineas: string[]) {
  const { x, ancho, ranura } = IMPRESORA;
  const avance = avanceTiquete(p);
  const suelto = rasgado(p);
  // El papel: crece hacia arriba desde la ranura; al rasgarse se levanta un poco.
  const base = ranura - suelto * 10;
  const alto = 24 + avance * RENGLON;
  const top = base - alto;
  const px = x + 8;
  const pw = ancho - 16;
  c.save();
  c.beginPath();
  c.rect(px - 10, -ARRIBA, pw + 20, ranura + ARRIBA);
  c.clip();
  c.beginPath();
  // Borde de arriba rasgado (el corte del tiquete anterior), irregular.
  c.moveTo(px, top + 4);
  for (let k = 0; k <= 16; k++) c.lineTo(px + (k / 16) * pw, top + (k % 2 ? 0 : 5) + ruido(k, 41) * 3);
  c.lineTo(px + pw, base);
  if (suelto > 0) {
    for (let k = 16; k >= 0; k--) c.lineTo(px + (k / 16) * pw, base - (k % 2 ? 0 : 5 * suelto) - ruido(k, 43) * 3 * suelto);
  } else {
    c.lineTo(px, base);
  }
  c.closePath();
  c.fillStyle = C.termico;
  c.fill();
  tinta(c, 2);
  // Texto: cada renglón sube con el papel; la tinta térmica no carga igual en cada letra.
  // Letra a la medida del papel: 24 caracteres caben sin montarse (la monoespaciada mide ~0,6 em).
  const paso = (pw - 14) / ANCHO_TIQUETE;
  c.font = `600 ${(paso / 0.62).toFixed(2)}px ${MONO}`;
  c.textAlign = 'left';
  lineas.forEach((linea, k) => {
    const y = top + 14 + (k + 1) * RENGLON - 4;
    if (y > base - 2) return;
    for (let j = 0; j < linea.length; j++) {
      c.fillStyle = `rgba(29,27,46,${0.62 + ruido(k * 40 + j, 17) * 0.38})`;
      c.fillText(linea[j]!, px + 7 + j * paso, y);
    }
  });
  c.restore();

  // El cuerpo de la impresora, encima del papel.
  caja(c, x, ranura, ancho, -ranura + APOYO + 8, 10);
  c.fillStyle = '#3A3656';
  c.fill();
  tinta(c, 3);
  c.beginPath();
  c.moveTo(x + 6, ranura + 8);
  c.lineTo(x + ancho - 6, ranura + 8);
  c.strokeStyle = C.tinta;
  c.lineWidth = 4;
  c.stroke();
  c.beginPath();
  c.arc(x + ancho - 24, ranura + 40, 6, 0, Math.PI * 2);
  c.fillStyle = C.menta;
  c.fill();
}

export interface OpcionesMostrador {
  /** Caja que define el tamaño de la escena (el canvas la llena). */
  caja: HTMLElement;
  lienzo: HTMLCanvasElement;
  /** Nombre de la tienda: pintado en la pared y en el encabezado del tiquete. */
  rotulo?: string;
  /** Progreso con el que arranca, sin animar (por defecto 0). */
  progresoInicial?: number;
  /** Recibe el progreso suavizado en cada cuadro. */
  alCambiar?: (p: number) => void;
}

export interface Mostrador {
  /** Nuevo progreso objetivo (0..1); la escena lo persigue con inercia. */
  irA: (p: number) => void;
  destruir: () => void;
}

export function montarMostrador(o: OpcionesMostrador): Mostrador {
  const c = o.lienzo.getContext('2d');
  const rotulo = o.rotulo ?? '';
  const lineas = renglones(rotulo || 'OmniBiz');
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
    c.setTransform(dpr, 0, 0, dpr, 0, 0);
    c.fillStyle = C.pared;
    c.fillRect(0, 0, w, h);
    c.setTransform(e.s * dpr, 0, 0, e.s * dpr, e.ax * dpr, e.ay * dpr);
    c.lineCap = 'round';
    c.lineJoin = 'round';
    pintarFondo(c, actual, rotulo);
    pintarPantalla(c, actual);
    pintarMostrador(c);
    pintarLector(c, actual);
    pintarImpresora(c, actual, lineas);
    // Los productos, de atrás hacia adelante: el último en llegar queda encima.
    PRODUCTOS.forEach((_, i) => producto(c, i, productoX(i, actual), APOYO));
    pintarLaser(c, actual);
    if (grano) {
      c.setTransform(dpr, 0, 0, dpr, 0, 0);
      c.fillStyle = grano;
      c.fillRect(0, 0, w, h);
    }
    o.alCambiar?.(actual);
  };

  // El progreso persigue al objetivo con inercia, como en el túnel.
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
  // El rótulo usa la letra de la landing: se repinta cuando termine de cargar.
  document.fonts?.ready.then(dibujar);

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
