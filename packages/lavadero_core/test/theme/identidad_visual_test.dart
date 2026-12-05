import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

void main() {
  test('barbería: siempre oscura y CTA con los extremos Navaja', () {
    for (final b in Brightness.values) {
      final i = IdentidadVisual.de(Vertical.barberia, b);
      expect(i.vertical, Vertical.barberia);
      expect(i.siempreOscura, isTrue);
      expect(i.marcaFuerte.colors, [
        NavajaColors.ctaInicio,
        NavajaColors.ctaFin,
      ]);
    }
  });

  test('lavadero conserva los degradados y colores existentes', () {
    final i = IdentidadVisual.de(Vertical.lavadero, Brightness.light);
    expect(i.siempreOscura, isFalse);
    expect(i.marca, LavaderoGradients.brand);
    expect(i.marcaFuerte, LavaderoGradients.brandStrong);
    expect(i.profundo, LavaderoGradients.deep);
    expect(i.sobreMarcaSuave, LavaderoColors.onBrandMuted);
    expect(i.exito, LavaderoColors.success);
    expect(i.sobreProfundo, LavaderoColors.white);
    expect(i.sobreProfundoSuave, LavaderoColors.onBrandMuted);
    expect(i.acento, LavaderoColors.aquaBright);
  });

  testWidgets('of() lee la extensión del tema', (tester) async {
    final i = IdentidadVisual.de(Vertical.barberia, Brightness.dark);
    late IdentidadVisual leida;
    await tester.pumpWidget(
      MaterialApp(
        theme: ThemeData(extensions: [i]),
        home: Builder(
          builder: (c) {
            leida = IdentidadVisual.of(c);
            return const SizedBox();
          },
        ),
      ),
    );
    expect(leida, same(i));
  });

  test('copyWith y lerp', () {
    final a = IdentidadVisual.de(Vertical.barberia, Brightness.dark);
    final b = IdentidadVisual.de(Vertical.lavadero, Brightness.light);
    expect(a.copyWith(exito: LavaderoColors.error).exito, LavaderoColors.error);
    expect(a.lerp(b, 0.2), a);
    expect(a.lerp(b, 0.8), b);
  });
}
