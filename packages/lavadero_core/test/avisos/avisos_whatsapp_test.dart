import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

void main() {
  group('normalizarTelefono', () {
    test('celular colombiano de 10 dígitos antepone 57', () {
      expect(AvisosWhatsapp.normalizarTelefono('3001234567'), '573001234567');
      expect(AvisosWhatsapp.normalizarTelefono('300 123-4567'), '573001234567');
    });

    test('con + o 11-15 dígitos se respeta', () {
      expect(
        AvisosWhatsapp.normalizarTelefono('+57 300 123 4567'),
        '573001234567',
      );
      expect(AvisosWhatsapp.normalizarTelefono('573001234567'), '573001234567');
      expect(AvisosWhatsapp.normalizarTelefono('+14155550123'), '14155550123');
    });

    test('otros casos son inválidos', () {
      for (final malo in [
        null,
        '',
        'abc',
        '2001234567',
        '300123',
        '+300123456',
        '1234567890123456',
        '300-ABC-4567',
      ]) {
        expect(
          AvisosWhatsapp.normalizarTelefono(malo),
          isNull,
          reason: '$malo',
        );
      }
    });
  });

  group('mensaje y enlace', () {
    // 10:00 hora Bogotá = 15:00 UTC del 12/10/2026.
    Reserva reserva({
      ReservaEstado estado = ReservaEstado.pendiente,
      String? placa = 'ABC123',
      String? nombre = 'Ana María Pérez',
      String? telefono = '3001234567',
    }) => Reserva(
      id: 'r1',
      sucursalId: 'b1',
      servicioId: 's1',
      clienteId: 'c1',
      fechaHoraInicio: DateTime.utc(2026, 10, 12, 15),
      fechaHoraFin: DateTime.utc(2026, 10, 12, 16),
      duracionEstimadaMinutos: 60,
      precio: 1,
      moneda: 'COP',
      estado: estado,
      vehiculoPlaca: placa,
      clienteNombre: nombre,
      clienteTelefono: telefono,
    );

    String? msg(Reserva r, DateTime ahora) => AvisosWhatsapp.mensaje(
      r,
      sucursal: 'Lavadero Centro',
      servicio: 'Lavado Completo',
      ahora: ahora,
    );

    test('recordatorio de mañana en hora de Bogotá', () {
      // 11/10 21:00 Bogotá = 12/10 02:00 UTC (ya es "mañana" solo según Bogotá).
      expect(
        msg(reserva(), DateTime.utc(2026, 10, 12, 2)),
        'Hola Ana, te esperamos mañana a las 10:00 en Lavadero Centro '
        'para tu Lavado Completo (placa ABC123).',
      );
    });

    test('hoy, y fecha corta cuando es más lejos', () {
      expect(
        msg(reserva(), DateTime.utc(2026, 10, 12, 12)),
        contains('te esperamos hoy a las 10:00'),
      );
      expect(
        msg(reserva(), DateTime.utc(2026, 10, 1, 12)),
        contains('te esperamos el lun 12 oct a las 10:00'),
      );
    });

    test('hora de madrugada UTC cae en el día anterior en Bogotá', () {
      final r = Reserva(
        id: 'r',
        sucursalId: 'b',
        servicioId: 's',
        clienteId: 'c',
        fechaHoraInicio: DateTime.utc(2026, 10, 13, 2),
        fechaHoraFin: DateTime.utc(2026, 10, 13, 3),
        duracionEstimadaMinutos: 60,
        precio: 1,
        moneda: 'COP',
        estado: ReservaEstado.pendiente,
      );
      expect(
        msg(r, DateTime.utc(2026, 10, 12, 12)),
        'Hola, te esperamos hoy a las 21:00 en Lavadero Centro para tu '
        'Lavado Completo.',
      );
    });

    test('sin placa se omite el paréntesis', () {
      expect(
        msg(reserva(placa: null), DateTime.utc(2026, 10, 12, 12)),
        isNot(contains('placa')),
      );
    });

    test('completada avisa que el carro está listo', () {
      expect(
        msg(
          reserva(estado: ReservaEstado.completada),
          DateTime.utc(2026, 10, 12, 12),
        ),
        'Hola Ana, tu carro ABC123 ya está listo en Lavadero Centro.',
      );
    });

    test('en progreso y cancelada no tienen aviso', () {
      for (final e in [ReservaEstado.enProgreso, ReservaEstado.cancelada]) {
        expect(msg(reserva(estado: e), DateTime.utc(2026, 10, 12)), isNull);
      }
    });

    test('enlace wa.me con el texto codificado; null sin teléfono válido', () {
      final uri = AvisosWhatsapp.enlace(
        reserva(),
        sucursal: 'Lavadero Centro',
        ahora: DateTime.utc(2026, 10, 12, 12),
      )!;
      expect(uri.host, 'wa.me');
      expect(uri.path, '/573001234567');
      expect(uri.queryParameters['text'], contains('Hola Ana'));
      expect(
        AvisosWhatsapp.enlace(reserva(telefono: null), sucursal: 'X'),
        isNull,
      );
      expect(
        AvisosWhatsapp.enlace(reserva(telefono: '123'), sucursal: 'X'),
        isNull,
      );
    });
  });
}
