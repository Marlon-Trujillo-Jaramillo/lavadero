import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

void main() {
  test('lib no lee LavaderoColors ni LavaderoGradients (usar el tema)', () {
    final patron = RegExp(r'LavaderoColors\.|LavaderoGradients\.');
    final hallazgos = <String>[];
    for (final f in Directory('lib').listSync(recursive: true)) {
      if (f is! File || !f.path.endsWith('.dart')) continue;
      final lineas = f.readAsLinesSync();
      for (var i = 0; i < lineas.length; i++) {
        if (patron.hasMatch(lineas[i])) hallazgos.add('${f.path}:${i + 1}');
      }
    }
    expect(hallazgos, isEmpty, reason: hallazgos.join('\n'));
  });
}
