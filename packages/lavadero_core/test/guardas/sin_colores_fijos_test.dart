import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

void main() {
  test('lavadero_core widgets sin colores ni degradados fijos de Lavadero', () {
    final patron = RegExp(r'LavaderoColors\.|LavaderoGradients\.');
    final infractores = <String>[];
    for (final f in Directory('lib/src/widgets').listSync(recursive: true)) {
      if (f is! File || !f.path.endsWith('.dart')) continue;
      final lineas = f.readAsLinesSync();
      for (var i = 0; i < lineas.length; i++) {
        if (patron.hasMatch(lineas[i])) infractores.add('${f.path}:${i + 1}');
      }
    }
    expect(infractores, isEmpty, reason: infractores.join('\n'));
  });
}
