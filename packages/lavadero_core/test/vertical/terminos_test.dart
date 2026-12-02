import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

void main() {
  group('Vertical.fromApi', () {
    test('acepta el valor de la API y el del --dart-define', () {
      expect(Vertical.fromApi('BARBERIA'), Vertical.barberia);
      expect(Vertical.fromApi('barberia'), Vertical.barberia);
      expect(Vertical.fromApi('LAVADERO'), Vertical.lavadero);
    });

    test('vacío o desconocido es lavadero', () {
      expect(Vertical.fromApi(null), Vertical.lavadero);
      expect(Vertical.fromApi(''), Vertical.lavadero);
      expect(Vertical.fromApi('TALLER'), Vertical.lavadero);
    });
  });

  group('Terminos', () {
    test('cada vertical tiene sus palabras', () {
      final lavadero = Terminos.de(Vertical.lavadero);
      final barberia = Terminos.de(Vertical.barberia);

      expect(lavadero.negocio, 'lavadero');
      expect(lavadero.elNegocio, 'el lavadero');
      expect(lavadero.servicio, 'lavado');
      expect(barberia.negocio, 'barbería');
      expect(barberia.elNegocio, 'la barbería');
      expect(barberia.delNegocio, 'de la barbería');
      expect(barberia.servicio, 'corte');
    });

    test('ninguna palabra de barbería menciona el lavadero', () {
      final textos = Terminos.de(Vertical.barberia).todos;
      for (final texto in textos) {
        expect(
          texto.toLowerCase(),
          isNot(matches(RegExp('lava|carro|auto'))),
          reason: texto,
        );
      }
    });

    test('capitalizar pone la primera letra en mayúscula', () {
      expect(Terminos.capitalizar('barbería'), 'Barbería');
      expect(Terminos.capitalizar(''), '');
    });
  });

  group('TenantSummary.fromJson', () {
    test('lee la vertical y, si falta, es lavadero', () {
      final conVertical = TenantSummary.fromJson({
        'id': '1',
        'slug': 'b',
        'nombre': 'B',
        'vertical': 'BARBERIA',
      });
      final sinVertical = TenantSummary.fromJson({
        'id': '1',
        'slug': 'l',
        'nombre': 'L',
      });

      expect(conVertical.vertical, Vertical.barberia);
      expect(sinVertical.vertical, Vertical.lavadero);
    });
  });
}
