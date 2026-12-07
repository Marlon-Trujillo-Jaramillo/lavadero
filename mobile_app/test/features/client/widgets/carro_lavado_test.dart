import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile_app/features/client/widgets/carro_lavado.dart';

void main() {
  group('EstadoLavado', () {
    test('sin empezar el carro está sucio y seco', () {
      final e = EstadoLavado.de(0);
      expect(e.sucio, 1);
      expect(e.espuma, 0);
      expect(e.mojado, 0);
      expect(e.brillo, 0);
    });

    test('terminado: limpio, seco y con brillo', () {
      final e = EstadoLavado.de(1);
      expect(e.sucio, 0);
      expect(e.espuma, 0);
      expect(e.mojado, 0);
      expect(e.brillo, 1);
    });

    test('las fases van en orden: espuma, luego agua, luego brillo', () {
      expect(EstadoLavado.de(0.2).espuma, 1);
      expect(EstadoLavado.de(0.45).mojado, 1);
      expect(EstadoLavado.de(0.45).espuma, 0);
      expect(EstadoLavado.de(0.95).brillo, greaterThan(0.5));
    });

    test('se satura fuera de 0..1', () {
      expect(EstadoLavado.de(-1).sucio, 1);
      expect(EstadoLavado.de(2).brillo, 1);
    });
  });

  testWidgets('CarroLavado se pinta y no se anuncia al lector de pantalla', (
    tester,
  ) async {
    final semantica = tester.ensureSemantics();
    await tester.pumpWidget(
      const MaterialApp(
        home: Center(
          child: SizedBox(
            width: 120,
            height: 44,
            child: CarroLavado(progreso: 0.3),
          ),
        ),
      ),
    );
    expect(find.byType(CustomPaint), findsWidgets);
    expect(find.bySemanticsLabel(RegExp('.+')), findsNothing);
    semantica.dispose();
  });
}
