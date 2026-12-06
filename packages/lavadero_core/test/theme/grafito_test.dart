import 'package:flutter/painting.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

/// Spec 023: la barbería no puede verse "café". Superficies, bordes y textos de
/// Navaja son grises neutros; el único tono cálido es el dorado de acento.
void main() {
  const neutros = {
    'canvas': NavajaColors.canvas,
    'superficie': NavajaColors.superficie,
    'tarjeta': NavajaColors.tarjeta,
    'borde': NavajaColors.borde,
    'bordeFuerte': NavajaColors.bordeFuerte,
    'texto': NavajaColors.texto,
    'textoSecundario': NavajaColors.textoSecundario,
    'profundoInicio': NavajaColors.profundoInicio,
    'profundoMedio': NavajaColors.profundoMedio,
    'profundoFin': NavajaColors.profundoFin,
  };

  for (final entrada in neutros.entries) {
    test('${entrada.key} es neutro (saturación ≤ 6 %)', () {
      expect(
        HSLColor.fromColor(entrada.value).saturation,
        lessThanOrEqualTo(0.06),
      );
    });
  }

  test('ninguna superficie tira a cálido: el rojo no supera al azul', () {
    for (final c in [
      NavajaColors.canvas,
      NavajaColors.superficie,
      NavajaColors.tarjeta,
      NavajaColors.borde,
    ]) {
      expect((c.r * 255).round(), lessThanOrEqualTo((c.b * 255).round()));
    }
  });
}
