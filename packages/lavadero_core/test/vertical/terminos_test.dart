import 'package:flutter/material.dart';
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

    test('expone vehículos e iconos según la vertical', () {
      final lavadero = Terminos.de(Vertical.lavadero);
      final barberia = Terminos.de(Vertical.barberia);

      expect(lavadero.usaVehiculos, isTrue);
      expect(lavadero.iconoServicio, Icons.local_car_wash_rounded);
      expect(lavadero.iconoCliente, Icons.directions_car_rounded);
      expect(barberia.usaVehiculos, isFalse);
      expect(barberia.iconoServicio, Icons.content_cut_rounded);
      expect(barberia.iconoCliente, Icons.person_rounded);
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

    test('todos incluye el empleado en singular y plural', () {
      expect(
        Terminos.lavadero.todos,
        containsAll(<String>['lavador', 'lavadores']),
      );
      expect(
        Terminos.barberia.todos,
        containsAll(<String>['barbero', 'barberos']),
      );
    });

    test('empleado expone el singular de cada vertical', () {
      expect(Terminos.lavadero.empleado, 'lavador');
      expect(Terminos.barberia.empleado, 'barbero');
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

  test('iconoMarca por vertical', () {
    expect(Terminos.de(Vertical.lavadero).iconoMarca, Icons.water_drop_rounded);
    expect(
      Terminos.de(Vertical.barberia).iconoMarca,
      Icons.content_cut_rounded,
    );
  });

  test('los ejemplos del asistente hablan del negocio de cada vertical', () {
    final barberia = Terminos.de(Vertical.barberia).ejemplosAsistente.join(' ');
    expect(barberia, isNot(contains('lav')));
    expect(barberia, contains('fade'));
    expect(
      Terminos.de(Vertical.lavadero).ejemplosAsistente,
      contains('¿Cuánto vale el lavado?'),
    );
  });
}
