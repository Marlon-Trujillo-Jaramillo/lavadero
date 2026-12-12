import 'dart:async';

import 'package:admin_web/features/dashboard/application/pregunta_negocio_controller.dart';
import 'package:admin_web/features/dashboard/widgets/pregunta_negocio_view.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockNegocioRepository extends Mock implements NegocioRepository {}

void main() {
  late MockNegocioRepository repo;

  setUp(() => repo = MockNegocioRepository());

  Future<void> montar(
    WidgetTester tester, {
    double ancho = 390,
    double alto = 1200,
    double espacioArriba = 0,
  }) async {
    tester.view.physicalSize = Size(ancho, alto);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [negocioRepositoryProvider.overrideWithValue(repo)],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: Scaffold(
            body: SingleChildScrollView(
              child: Column(
                children: [
                  SizedBox(height: espacioArriba),
                  const PreguntaNegocioView(),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Future<void> preguntarConBoton(
    WidgetTester tester,
    RespuestaNegocio respuesta,
  ) async {
    when(() => repo.preguntar(any())).thenAnswer((_) async => respuesta);
    await montar(tester);
    await tester.enterText(find.byType(TextField), '¿Cómo va mi negocio?');
    await tester.pump();
    await tester.tap(find.text('Preguntar'));
    await tester.pumpAndSettle();
  }

  testWidgets('el campo vacío deshabilita el botón y no muestra respuesta', (
    tester,
  ) async {
    await montar(tester);

    expect(find.text('Pregúntale a tu negocio'), findsOneWidget);
    expect(
      find.text(
        'Agenda de hoy y mañana, insumos por comprar y servicios por facturar.',
      ),
      findsOneWidget,
    );
    expect(
      tester.widget<LoadingButton>(find.byType(LoadingButton)).onPressed,
      isNull,
    );
    expect(find.textContaining('Respondió el asistente'), findsNothing);

    await tester.tap(find.text('Preguntar'));
    await tester.pump();

    verifyNever(() => repo.preguntar(any()));
  });

  testWidgets('una sugerencia llena el campo y envía esa pregunta', (
    tester,
  ) async {
    const pregunta = '¿Qué me falta comprar?';
    when(() => repo.preguntar(any())).thenAnswer(
      (_) async => const RespuestaNegocio(
        texto: 'Debes comprar shampoo.',
        areas: ['inventario'],
        motor: 'reglas',
        fueraDeAlcance: false,
      ),
    );
    await montar(tester);

    await tester.tap(find.text('Qué comprar'));
    await tester.pumpAndSettle();

    expect(
      tester.widget<TextField>(find.byType(TextField)).controller?.text,
      pregunta,
    );
    expect(find.text('Debes comprar shampoo.'), findsOneWidget);
    verify(() => repo.preguntar(pregunta)).called(1);
  });

  testWidgets('al responder, la tarjeta sube para que se vea la respuesta', (
    tester,
  ) async {
    when(() => repo.preguntar(any())).thenAnswer(
      (_) async => const RespuestaNegocio(
        texto: 'Debes comprar shampoo.',
        areas: ['inventario'],
        motor: 'reglas',
        fueraDeAlcance: false,
      ),
    );
    // Como en el Dashboard: la tarjeta es lo último de una página larga.
    await montar(tester, alto: 600, espacioArriba: 900);
    await tester.drag(
      find.byType(SingleChildScrollView),
      const Offset(0, -2000),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Qué comprar'));
    await tester.pumpAndSettle();

    expect(
      tester.getBottomLeft(find.text('Debes comprar shampoo.')).dy,
      lessThanOrEqualTo(600),
    );
  });

  testWidgets('Enter envía la pregunta escrita', (tester) async {
    when(() => repo.preguntar(any())).thenAnswer(
      (_) async => const RespuestaNegocio(
        texto: 'Hay 4 servicios agendados.',
        areas: ['agenda'],
        motor: 'grafo',
        fueraDeAlcance: false,
      ),
    );
    await montar(tester);
    await tester.enterText(find.byType(TextField), '  ¿Qué hay mañana?  ');

    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pumpAndSettle();

    expect(find.text('Hay 4 servicios agendados.'), findsOneWidget);
    verify(() => repo.preguntar('¿Qué hay mañana?')).called(1);
  });

  testWidgets('Enter con solo espacios no consulta el repositorio', (
    tester,
  ) async {
    await montar(tester);
    await tester.enterText(find.byType(TextField), '   ');

    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pump();

    expect(
      tester.widget<LoadingButton>(find.byType(LoadingButton)).onPressed,
      isNull,
    );
    verifyNever(() => repo.preguntar(any()));
  });

  testWidgets('una petición pendiente bloquea acciones y otro Enter', (
    tester,
  ) async {
    final pendiente = Completer<RespuestaNegocio>();
    when(() => repo.preguntar(any())).thenAnswer((_) => pendiente.future);
    await montar(tester);
    await tester.enterText(find.byType(TextField), '¿Cómo va mi negocio?');

    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pump();

    expect(
      tester.widget<LoadingButton>(find.byType(LoadingButton)).isLoading,
      isTrue,
    );
    for (final chip in tester.widgetList<ActionChip>(find.byType(ActionChip))) {
      expect(chip.onPressed, isNull);
    }

    await tester.tap(find.byType(TextField));
    await tester.pump();
    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pump();

    verify(() => repo.preguntar('¿Cómo va mi negocio?')).called(1);

    pendiente.complete(
      const RespuestaNegocio(
        texto: 'El negocio va bien.',
        areas: ['agenda'],
        motor: 'grafo',
        fueraDeAlcance: false,
      ),
    );
    await tester.pumpAndSettle();

    expect(
      tester.widget<LoadingButton>(find.byType(LoadingButton)).isLoading,
      isFalse,
    );
    expect(find.text('El negocio va bien.'), findsOneWidget);
  });

  testWidgets('solo se conservan y envían 300 caracteres', (tester) async {
    final pregunta301 = List<String>.filled(301, 'a').join();
    final pregunta300 = pregunta301.substring(0, 300);
    when(() => repo.preguntar(any())).thenAnswer(
      (_) async => const RespuestaNegocio(
        texto: 'Respuesta recibida.',
        areas: ['agenda'],
        motor: 'reglas',
        fueraDeAlcance: false,
      ),
    );
    await montar(tester);

    await tester.enterText(find.byType(TextField), pregunta301);
    await tester.pump();

    expect(
      tester.widget<TextField>(find.byType(TextField)).controller?.text,
      pregunta300,
    );

    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pumpAndSettle();

    final enviada =
        verify(() => repo.preguntar(captureAny())).captured.single as String;
    expect(enviada, pregunta300);
    expect(enviada, hasLength(300));
  });

  testWidgets('la respuesta conserva párrafos y muestra viñetas como lista', (
    tester,
  ) async {
    await preguntarConBoton(
      tester,
      const RespuestaNegocio(
        texto:
            'Agenda de mañana:\n• 3 lavados confirmados\n• 2 servicios por cobrar',
        areas: ['agenda'],
        motor: 'grafo',
        fueraDeAlcance: false,
      ),
    );

    expect(find.text('Agenda de mañana:'), findsOneWidget);
    expect(find.text('•'), findsNWidgets(2));
    expect(find.text('3 lavados confirmados'), findsOneWidget);
    expect(find.text('2 servicios por cobrar'), findsOneWidget);
  });

  testWidgets('el motor grafo informa que respondió con IA', (tester) async {
    await preguntarConBoton(
      tester,
      const RespuestaNegocio(
        texto: 'Respuesta generada.',
        areas: ['agenda'],
        motor: 'grafo',
        fueraDeAlcance: false,
      ),
    );

    expect(find.text('Respondió el asistente con IA'), findsOneWidget);
    expect(find.text('Respondió el asistente sin IA'), findsNothing);
  });

  testWidgets('el motor reglas informa que respondió sin IA', (tester) async {
    await preguntarConBoton(
      tester,
      const RespuestaNegocio(
        texto: 'Respuesta de reglas.',
        areas: ['inventario'],
        motor: 'reglas',
        fueraDeAlcance: false,
      ),
    );

    expect(find.text('Respondió el asistente sin IA'), findsOneWidget);
    expect(find.text('Respondió el asistente con IA'), findsNothing);
  });

  testWidgets('un error de la API se muestra en ErrorBanner', (tester) async {
    when(() => repo.preguntar(any())).thenThrow(
      const ApiException(
        message: 'No pudimos consultar el negocio.',
        statusCode: 500,
      ),
    );
    await montar(tester);
    await tester.enterText(find.byType(TextField), '¿Cómo va mi negocio?');
    await tester.pump();

    await tester.tap(find.text('Preguntar'));
    await tester.pumpAndSettle();

    expect(find.byType(ErrorBanner), findsOneWidget);
    expect(find.text('No pudimos consultar el negocio.'), findsOneWidget);
    expect(find.textContaining('Respondió el asistente'), findsNothing);
  });

  testWidgets('un error inesperado también se muestra y libera el botón', (
    tester,
  ) async {
    when(() => repo.preguntar(any())).thenThrow(const FormatException('x'));
    await montar(tester);
    await tester.enterText(find.byType(TextField), '¿Qué hay mañana?');

    await tester.testTextInput.receiveAction(TextInputAction.send);
    await tester.pumpAndSettle();

    expect(find.byType(ErrorBanner), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);
  });

  testWidgets('a 390 px cada chip cabe en una línea y el botón queda debajo', (
    tester,
  ) async {
    await montar(tester);

    final campo = tester.getRect(find.byType(TextField));
    final boton = tester.getRect(find.byType(LoadingButton));
    expect(boton.top, greaterThanOrEqualTo(campo.bottom));
    final alturas = {
      for (final etiqueta in [
        'Agenda de mañana',
        'Qué comprar',
        'Qué facturar',
      ])
        tester
            .getSize(
              find.descendant(
                of: find.byType(ActionChip),
                matching: find.text(etiqueta),
              ),
            )
            .height,
    };
    expect(alturas, hasLength(1), reason: 'ningún chip parte su texto');
    expect(tester.takeException(), isNull);
  });
}
