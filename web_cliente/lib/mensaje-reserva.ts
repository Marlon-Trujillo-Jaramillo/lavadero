const ZONA = 'America/Bogota';

function partes(fecha: Date, opciones: Intl.DateTimeFormatOptions): Record<string, string> {
  const f = new Intl.DateTimeFormat('es-CO', { timeZone: ZONA, ...opciones });
  return Object.fromEntries(f.formatToParts(fecha).map((p) => [p.type, p.value.replace(/\./g, '')]));
}

/** "sáb 13 dic" en hora de Bogotá. */
export function fechaCorta(instante: Date): string {
  const p = partes(instante, { weekday: 'short', day: 'numeric', month: 'short' });
  return `${p.weekday} ${p.day} ${p.month}`;
}

/** "10:00" en hora de Bogotá. */
export function horaCorta(instante: Date): string {
  const p = partes(instante, { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
  return `${p.hour}:${p.minute}`;
}

export function armarMensaje(a: { descripcion: string; instante: Date; negocio: string }): string {
  const d = a.descripcion.charAt(0).toUpperCase() + a.descripcion.slice(1).toLowerCase();
  return `Hola, quiero reservar ${d} el ${fechaCorta(a.instante)} a las ${horaCorta(a.instante)} en ${a.negocio}`;
}

/** Enlace de WhatsApp, o null si el negocio no configuró número. */
export function enlaceWhatsApp(numero: string | undefined, mensaje: string): string | null {
  const limpio = (numero ?? '').replace(/\D/g, '');
  return limpio ? `https://wa.me/${limpio}?text=${encodeURIComponent(mensaje)}` : null;
}
