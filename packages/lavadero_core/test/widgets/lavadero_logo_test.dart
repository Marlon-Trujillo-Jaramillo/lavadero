import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

Widget _app(Widget child, {Vertical vertical = Vertical.lavadero}) =>
    MaterialApp(
      theme: ThemeData(
        extensions: [IdentidadVisual.de(vertical, Brightness.light)],
      ),
      home: Scaffold(body: child),
    );

void main() {
  testWidgets('logo de barbería usa la tijera y no la gota', (tester) async {
    await tester.pumpWidget(
      _app(
        LavaderoLogo(terminos: Terminos.de(Vertical.barberia)),
        vertical: Vertical.barberia,
      ),
    );
    expect(find.byIcon(Icons.content_cut_rounded), findsOneWidget);
    expect(find.byIcon(Icons.water_drop_rounded), findsNothing);
  });

  testWidgets('logo sin extensión de tema no falla', (tester) async {
    await tester.pumpWidget(
      const MaterialApp(home: Scaffold(body: LavaderoLogo())),
    );
    expect(tester.takeException(), isNull);
  });
}
