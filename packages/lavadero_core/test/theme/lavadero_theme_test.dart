import 'dart:io';
import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart' show FontLoader;
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

void main() {
  group('LavaderoTheme.de(barberia)', () {
    final tema = LavaderoTheme.de(Vertical.barberia);

    test('oscuro fijo con latón, canvas y extensión de identidad', () {
      expect(tema.modo, ThemeMode.dark);
      expect(tema.oscuro.colorScheme.primary, NavajaColors.laton);
      expect(tema.oscuro.scaffoldBackgroundColor, NavajaColors.canvas);
      expect(
        tema.oscuro.extension<IdentidadVisual>()!.vertical,
        Vertical.barberia,
      );
      expect(tema.claro.colorScheme.primary, NavajaColors.laton);
    });

    test('Bebas Neue solo en display y headline', () {
      final t = tema.oscuro.textTheme;
      for (final s in [
        t.displayLarge,
        t.displayMedium,
        t.displaySmall,
        t.headlineLarge,
        t.headlineMedium,
        t.headlineSmall,
      ]) {
        expect(s!.fontFamily, contains('BebasNeue'));
      }
      for (final s in [t.titleLarge, t.bodyMedium, t.labelLarge]) {
        expect(s!.fontFamily, contains('PlusJakartaSans'));
      }
    });

    test('el ColorScheme no usa colores aqua/ocean', () {
      final prohibidos = {
        LavaderoColors.ocean,
        LavaderoColors.oceanBright,
        LavaderoColors.aqua,
        LavaderoColors.aquaBright,
        LavaderoColors.aquaDeep,
      };
      final c = tema.oscuro.colorScheme;
      final usados = [
        c.primary,
        c.onPrimary,
        c.primaryContainer,
        c.onPrimaryContainer,
        c.secondary,
        c.onSecondary,
        c.secondaryContainer,
        c.onSecondaryContainer,
        c.tertiary,
        c.onTertiary,
        c.tertiaryContainer,
        c.onTertiaryContainer,
        c.error,
        c.onError,
        c.errorContainer,
        c.onErrorContainer,
        c.surface,
        c.onSurface,
        c.onSurfaceVariant,
        c.outline,
        c.outlineVariant,
        c.inverseSurface,
        c.onInverseSurface,
        c.inversePrimary,
      ];
      expect(usados.where(prohibidos.contains), isEmpty);
    });
  });

  test('lavadero no cambia: light()/dark() se conservan', () {
    final tema = LavaderoTheme.de(Vertical.lavadero);
    expect(tema.modo, ThemeMode.system);
    expect(tema.claro.colorScheme, LavaderoTheme.light().colorScheme);
    expect(tema.oscuro.colorScheme, LavaderoTheme.dark().colorScheme);
    expect(
      tema.claro.textTheme.headlineMedium!.fontFamily,
      contains('PlusJakartaSans'),
    );
    expect(
      LavaderoTheme.light().extension<IdentidadVisual>()!.vertical,
      Vertical.lavadero,
    );
  });

  testWidgets(
    'golden: tildes y eñe en Bebas Neue',
    (tester) async {
      final t = LavaderoTheme.de(Vertical.barberia).oscuro;
      await tester.runAsync(() async {
        final loader = FontLoader(LavaderoTypography.fuenteNavaja)
          ..addFont(_bytes('assets/fonts/BebasNeue-Regular.ttf'));
        await loader.load();
      });
      await tester.pumpWidget(
        MaterialApp(
          theme: t,
          home: RepaintBoundary(
            key: const ValueKey('g'),
            child: Container(
              width: 520,
              height: 90,
              color: NavajaColors.canvas,
              alignment: Alignment.center,
              child: Text(
                'CORTE CLÁSICO DISEÑO',
                style: t.textTheme.headlineMedium,
              ),
            ),
          ),
        ),
      );
      await expectLater(
        find.byKey(const ValueKey('g')),
        matchesGoldenFile('goldens/navaja_titular.png'),
      );
    },
    // El rasterizado de fuentes cambia entre sistemas: la imagen se generó y
    // revisó a ojo en macOS; en el CI (Linux) daría diferencias de píxel.
    skip: !Platform.isMacOS,
  );
}

Future<ByteData> _bytes(String path) async =>
    ByteData.sublistView(await File(path).readAsBytes());
