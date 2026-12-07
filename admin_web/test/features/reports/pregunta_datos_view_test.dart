import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/features/reports/widgets/pregunta_datos_view.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockDatosRepository extends Mock implements DatosRepository {}

void main() {
  late MockDatosRepository repo;

  setUp(() => repo = MockDatosRepository());

  Future<void> preguntar(WidgetTester tester, RespuestaDatos respuesta) async {
    tester.view.physicalSize = const Size(390, 1200);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    when(() => repo.preguntar(any())).thenAnswer((_) async => respuesta);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [datosRepositoryProvider.overrideWithValue(repo)],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const Scaffold(
            body: SingleChildScrollView(child: PreguntaDatosView()),
          ),
        ),
      ),
    );
    await tester.enterText(find.byType(TextField), '¿Cuánto vendí ayer?');
    await tester.pump();
    await tester.tap(find.text('Preguntar'));
    await tester.pumpAndSettle();
  }

  testWidgets('un solo valor se muestra grande y en pesos', (tester) async {
    await preguntar(
      tester,
      const RespuestaDatos(
        tipo: 'resultado',
        titulo: 'Ventas de ayer',
        columnas: ['total_ventas'],
        filas: [
          // Los montos llegan con decimales (numeric en Postgres); los conteos, enteros.
          [125000.0],
        ],
        sql: 'SELECT 1',
      ),
    );

    expect(find.text('Ventas de ayer'), findsOneWidget);
    expect(find.text(r'$125.000'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('un conteo no se muestra como dinero', (tester) async {
    await preguntar(
      tester,
      const RespuestaDatos(
        tipo: 'resultado',
        titulo: 'Servicios de ayer',
        columnas: ['total_servicios'],
        filas: [
          [12],
        ],
        sql: 'SELECT 1',
      ),
    );

    expect(find.text('12'), findsOneWidget);
  });

  testWidgets('el botón no pregunta con el campo vacío', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [datosRepositoryProvider.overrideWithValue(repo)],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const Scaffold(
            body: SingleChildScrollView(child: PreguntaDatosView()),
          ),
        ),
      ),
    );
    await tester.tap(find.text('Preguntar'));
    await tester.pump();

    verifyNever(() => repo.preguntar(any()));
  });

  testWidgets('varias filas se muestran en una tabla', (tester) async {
    await preguntar(
      tester,
      const RespuestaDatos(
        tipo: 'resultado',
        titulo: 'Por servicio',
        columnas: ['servicio', 'cantidad'],
        filas: [
          ['Lavado', 3],
          ['Pulido', null],
        ],
        truncado: true,
      ),
    );

    expect(find.byType(DataTable), findsOneWidget);
    expect(find.text('Lavado'), findsOneWidget);
    expect(find.text('3'), findsOneWidget);
    expect(find.text('Se muestran las primeras 200 filas.'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('sin_respuesta muestra el mensaje', (tester) async {
    await preguntar(
      tester,
      const RespuestaDatos(
        tipo: 'sin_respuesta',
        mensaje: 'Eso no lo puedo responder con tus datos.',
      ),
    );

    expect(
      find.text('Eso no lo puedo responder con tus datos.'),
      findsOneWidget,
    );
    expect(find.byType(ErrorBanner), findsNothing);
  });

  testWidgets('Ver consulta muestra el SQL', (tester) async {
    await preguntar(
      tester,
      const RespuestaDatos(
        tipo: 'resultado',
        columnas: ['total'],
        filas: [
          [10],
        ],
        sql: 'SELECT sum(total) FROM ventas',
      ),
    );

    await tester.tap(find.text('Ver consulta'));
    await tester.pumpAndSettle();

    expect(find.text('SELECT sum(total) FROM ventas'), findsOneWidget);
  });
}
