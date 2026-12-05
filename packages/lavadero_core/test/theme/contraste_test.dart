import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

double _contraste(Color a, Color b) {
  final la = a.computeLuminance();
  final lb = b.computeLuminance();
  return (math.max(la, lb) + 0.05) / (math.min(la, lb) + 0.05);
}

/// Texto blanco y secundario sobre los degradados que llevan texto debe pasar
/// WCAG AA (4.5:1) en cada parada del degradado.
void main() {
  for (final entrada in {
    'deep': LavaderoGradients.deep,
    'brandStrong': LavaderoGradients.brandStrong,
  }.entries) {
    for (final color in entrada.value.colors) {
      test('${entrada.key}: blanco y onBrandMuted ≥ 4.5:1 sobre $color', () {
        expect(
          _contraste(LavaderoColors.white, color),
          greaterThanOrEqualTo(4.5),
        );
        expect(
          _contraste(LavaderoColors.onBrandMuted, color),
          greaterThanOrEqualTo(4.5),
        );
      });
    }
  }

  group('Navaja', () {
    final i = IdentidadVisual.de(Vertical.barberia, Brightness.dark);
    void par(String n, Color a, Color b) => test('$n ≥ 4.5:1', () {
      expect(_contraste(a, b), greaterThanOrEqualTo(4.5));
    });
    par('texto/canvas', NavajaColors.texto, NavajaColors.canvas);
    par('texto/superficie', NavajaColors.texto, NavajaColors.superficie);
    par('texto/tarjeta', NavajaColors.texto, NavajaColors.tarjeta);
    par(
      'textoSecundario/superficie',
      NavajaColors.textoSecundario,
      NavajaColors.superficie,
    );
    par(
      'textoSecundario/tarjeta',
      NavajaColors.textoSecundario,
      NavajaColors.tarjeta,
    );
    par('laton/superficie', NavajaColors.laton, NavajaColors.superficie);
    par('onPrimary/laton', NavajaColors.ctaTexto, NavajaColors.laton);
    par('ctaTexto/ctaInicio', NavajaColors.ctaTexto, NavajaColors.ctaInicio);
    par('ctaTexto/ctaFin', NavajaColors.ctaTexto, NavajaColors.ctaFin);
    for (final c in i.profundo.colors) {
      par('sobreProfundo/profundo $c', i.sobreProfundo, c);
      par('sobreProfundoSuave/profundo $c', i.sobreProfundoSuave, c);
      test('acento ≥ 3:1 sobre profundo $c', () {
        expect(_contraste(i.acento, c), greaterThanOrEqualTo(3.0));
      });
    }
    for (final c in i.marcaFuerte.colors) {
      par('sobreMarca/marcaFuerte $c', i.sobreMarca, c);
      par('sobreMarcaSuave/marcaFuerte $c', i.sobreMarcaSuave, c);
    }
    par('exito/contenedor', i.exito, i.exitoContenedor);
    par('alerta/contenedor', i.alerta, i.alertaContenedor);
    par('exito/superficie', i.exito, NavajaColors.superficie);
    par('alerta/superficie', i.alerta, NavajaColors.superficie);
    par('info/superficie', i.info, NavajaColors.superficie);
    par('error/superficie', NavajaColors.error, NavajaColors.superficie);
  });
}
