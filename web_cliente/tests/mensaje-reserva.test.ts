import { describe, expect, it } from 'vitest';
import { armarMensaje, enlaceWhatsApp, fechaCorta, horaCorta } from '@/lib/mensaje-reserva';
import { proximosDias } from '@/lib/horarios';
import { slugify } from '@/lib/slug';

const instante = new Date('2026-12-12T15:00:00Z'); // sáb 12 dic, 10:00 en Bogotá

describe('mensaje de reserva', () => {
  it('formatea fecha y hora en Bogotá', () => {
    expect(fechaCorta(instante)).toBe('sáb 12 dic');
    expect(horaCorta(instante)).toBe('10:00');
  });
  it('arma el texto completo', () => {
    expect(armarMensaje({ descripcion: 'Fade medio + barba perfilada', instante, negocio: 'Navaja Barber Studio' })).toBe(
      'Hola, quiero reservar Fade medio + barba perfilada el sáb 12 dic a las 10:00 en Navaja Barber Studio',
    );
  });
  it('arma el enlace o devuelve null sin número', () => {
    expect(enlaceWhatsApp('+57 323 307 5596', 'Hola ñ')).toBe('https://wa.me/573233075596?text=Hola%20%C3%B1');
    expect(enlaceWhatsApp(undefined, 'x')).toBeNull();
    expect(enlaceWhatsApp('  ', 'x')).toBeNull();
  });
});

describe('proximosDias', () => {
  it('da hoy y 6 más en hora de Bogotá', () => {
    // 2026-12-13 02:00 UTC sigue siendo el 12 en Bogotá.
    const dias = proximosDias(new Date('2026-12-13T02:00:00Z'));
    expect(dias).toHaveLength(7);
    expect(dias[0]).toBe('2026-12-12');
    expect(dias[6]).toBe('2026-12-18');
  });
});

describe('slugify', () => {
  it('convierte el nombre en ruta', () => {
    expect(slugify('Navaja Barber Studio')).toBe('navaja-barber-studio');
    expect(slugify('  Peluquería Ñandú & Co. ')).toBe('peluqueria-nandu-co');
  });
});
