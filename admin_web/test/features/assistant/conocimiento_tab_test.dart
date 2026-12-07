import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/features/assistant/conocimiento_tab.dart';
import 'package:admin_web/features/shared/widgets/admin_page.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockConocimientoRepository extends Mock
    implements ConocimientoRepository {}

void main() {
  late MockConocimientoRepository repo;

  final cuidados = DocumentoConocimiento(
    id: 'd-1',
    titulo: 'Cuidados después del lavado',
    categoria: CategoriaConocimiento.cuidados,
    contenido: 'No uses productos abrasivos sobre la pintura.',
    activo: true,
    fragmentos: 3,
    fragmentosSinVector: 2,
    actualizadoEn: DateTime.utc(2026, 12, 7, 15),
  );
  final parqueadero = DocumentoConocimiento(
    id: 'd-2',
    titulo: 'Política de parqueadero',
    categoria: CategoriaConocimiento.politica,
    contenido: 'El parqueadero está sujeto a disponibilidad.',
    activo: false,
    fragmentos: 1,
    fragmentosSinVector: 0,
    actualizadoEn: DateTime.utc(2026, 12, 6, 15),
  );

  setUpAll(() => registerFallbackValue(CategoriaConocimiento.politica));

  setUp(() {
    repo = MockConocimientoRepository();
    when(() => repo.listar()).thenAnswer((_) async => [cuidados, parqueadero]);
  });

  Future<void> pintar(
    WidgetTester tester, {
    Size size = const Size(1440, 1000),
  }) async {
    tester.view.physicalSize = size;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [conocimientoRepositoryProvider.overrideWithValue(repo)],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const Scaffold(body: AdminPage(body: ConocimientoTab())),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> probar(WidgetTester tester, String pregunta) async {
    await tester.enterText(
      find.widgetWithText(TextFormField, 'Pregunta'),
      pregunta,
    );
    await tester.tap(find.text('Probar'));
    await tester.pumpAndSettle();
  }

  testWidgets('muestra documentos y el aviso de vectores en escritorio', (
    tester,
  ) async {
    await pintar(tester, size: const Size(1920, 1080));

    expect(
      find.text(
        'Lo que escribas aquí lo usa el asistente para responder preguntas '
        'de tus clientes, y cita de qué documento sacó la respuesta.',
      ),
      findsOneWidget,
    );
    expect(find.text('Cuidados después del lavado'), findsOneWidget);
    expect(find.text('Cuidados'), findsOneWidget);
    expect(find.text('Activo'), findsOneWidget);
    expect(find.text('Inactivo'), findsOneWidget);
    expect(
      find.text(
        'Se busca solo por palabras hasta que el servicio de IA esté encendido',
      ),
      findsOneWidget,
    );

    final documentos = tester.getTopLeft(find.text('Documentos'));
    final prueba = tester.getTopLeft(find.text('Probar una pregunta'));
    expect(prueba.dy, closeTo(documentos.dy, 0.1));
    expect(prueba.dx, greaterThan(documentos.dx));
    expect(tester.takeException(), isNull);
  });

  testWidgets('el estado vacío permite crear el primer documento', (
    tester,
  ) async {
    when(() => repo.listar()).thenAnswer((_) async => []);
    await pintar(tester);

    expect(find.byType(EmptyState), findsOneWidget);
    expect(find.text('Crear el primero'), findsOneWidget);
    expect(find.text('Nuevo documento'), findsOneWidget);
    expect(
      find.text('El asistente respondería que no tiene esa información.'),
      findsNothing,
    );

    await tester.tap(find.text('Crear el primero'));
    await tester.pumpAndSettle();

    expect(find.byType(LavaderoFormDialog), findsOneWidget);
    expect(find.byType(Switch), findsNothing);
  });

  testWidgets('un error de carga no muestra vacío y reintenta tras probar', (
    tester,
  ) async {
    var cargas = 0;
    when(() => repo.listar()).thenAnswer((_) async {
      cargas++;
      if (cargas == 1) {
        throw const ApiException(
          statusCode: 500,
          message: 'No se pudo cargar la base',
        );
      }
      return [cuidados];
    });
    when(() => repo.probar('Pregunta')).thenThrow(
      const ApiException(
        statusCode: 500,
        message: 'No se pudo probar la pregunta',
      ),
    );
    await pintar(tester);

    expect(find.byType(ErrorBanner), findsOneWidget);
    expect(find.text('No se pudo cargar la base'), findsOneWidget);
    expect(find.byType(EmptyState), findsNothing);
    expect(find.text('Crear el primero'), findsNothing);

    await probar(tester, 'Pregunta');

    expect(find.text('No se pudo cargar la base'), findsOneWidget);
    expect(find.text('No se pudo probar la pregunta'), findsOneWidget);
    expect(find.byType(ErrorBanner), findsNWidgets(2));
    expect(find.byType(EmptyState), findsNothing);

    await tester.tap(find.text('Reintentar'));
    await tester.pumpAndSettle();

    verify(() => repo.listar()).called(2);
    expect(find.text('Cuidados después del lavado'), findsOneWidget);
    expect(find.text('No se pudo cargar la base'), findsNothing);
    expect(find.text('No se pudo probar la pregunta'), findsOneWidget);
    expect(find.byType(EmptyState), findsNothing);
  });

  testWidgets('distingue una búsqueda vacía completada del estado inicial', (
    tester,
  ) async {
    when(
      () => repo.probar('¿Tienen servicio a domicilio?'),
    ).thenAnswer((_) async => []);
    await pintar(tester);

    expect(
      find.text('El asistente respondería que no tiene esa información.'),
      findsNothing,
    );
    await probar(tester, '¿Tienen servicio a domicilio?');

    verify(() => repo.probar('¿Tienen servicio a domicilio?')).called(1);
    expect(
      find.text('El asistente respondería que no tiene esa información.'),
      findsOneWidget,
    );
  });

  testWidgets('una prueba que falla muestra el error y no el vacío', (
    tester,
  ) async {
    when(
      () => repo.probar('¿Reciben Nequi?'),
    ).thenThrow(const ApiException(message: 'Sin conexión'));
    await pintar(tester);

    await probar(tester, '¿Reciben Nequi?');

    expect(find.text('Sin conexión'), findsOneWidget);
    expect(
      find.text('El asistente respondería que no tiene esa información.'),
      findsNothing,
    );
  });

  testWidgets('los fragmentos muestran su documento, texto y origen', (
    tester,
  ) async {
    when(() => repo.probar('¿Cómo cuido el auto?')).thenAnswer(
      (_) async => const [
        FragmentoEncontrado(
          documentoId: 'd-1',
          titulo: 'Cuidados de pintura',
          texto: 'Evita esponjas abrasivas.',
          puntaje: 0.03125,
          encontradoPor: OrigenFragmento.texto,
        ),
        FragmentoEncontrado(
          documentoId: 'd-2',
          titulo: 'Encerado',
          texto: 'El encerado protege el brillo.',
          puntaje: 0.02,
          encontradoPor: OrigenFragmento.vector,
        ),
        FragmentoEncontrado(
          documentoId: 'd-3',
          titulo: 'Lavado',
          texto: 'Seca con microfibra limpia.',
          puntaje: 0.01,
          encontradoPor: OrigenFragmento.ambas,
        ),
      ],
    );
    await pintar(tester);

    await probar(tester, '¿Cómo cuido el auto?');

    expect(find.text('Cuidados de pintura'), findsOneWidget);
    expect(find.text('Evita esponjas abrasivas.'), findsOneWidget);
    expect(find.text('Por palabras'), findsOneWidget);
    expect(find.text('Por significado'), findsOneWidget);
    expect(find.text('Por ambas'), findsOneWidget);
  });

  testWidgets('apila las secciones a 390 px sin desbordes', (tester) async {
    when(() => repo.probar('Pregunta')).thenAnswer(
      (_) async => const [
        FragmentoEncontrado(
          documentoId: 'd-1',
          titulo: 'Cuidados de pintura',
          texto:
              'Un fragmento suficientemente largo para comprobar que el texto '
              'se ajusta al ancho disponible en una ventana de teléfono.',
          puntaje: 0.03125,
          encontradoPor: OrigenFragmento.ambas,
        ),
      ],
    );
    await pintar(tester, size: const Size(390, 844));

    final documentos = tester.getTopLeft(find.text('Documentos'));
    final prueba = tester.getTopLeft(find.text('Probar una pregunta'));
    expect(prueba.dy, greaterThan(documentos.dy));

    await probar(tester, 'Pregunta');

    expect(find.text('Por ambas'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('crea un documento, muestra el contador y recarga', (
    tester,
  ) async {
    var cargas = 0;
    when(() => repo.listar()).thenAnswer((_) async {
      cargas++;
      return cargas == 1 ? [] : [cuidados];
    });
    when(
      () => repo.crear(
        titulo: 'Cuidados después del lavado',
        categoria: CategoriaConocimiento.cuidados,
        contenido: 'Contenido de prueba',
        activo: true,
      ),
    ).thenAnswer((_) async => 'd-1');
    await pintar(tester);

    await tester.tap(find.text('Nuevo documento'));
    await tester.pumpAndSettle();
    await tester.enterText(
      find.widgetWithText(TextFormField, 'Título'),
      'Cuidados después del lavado',
    );
    await tester.enterText(
      find.widgetWithText(TextFormField, 'Contenido'),
      'Contenido de prueba',
    );
    await tester.pump();
    expect(find.text('19 / 8000'), findsOneWidget);

    await tester.tap(
      find.byType(DropdownButtonFormField<CategoriaConocimiento>),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Cuidados').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Crear documento'));
    await tester.pumpAndSettle();

    verify(
      () => repo.crear(
        titulo: 'Cuidados después del lavado',
        categoria: CategoriaConocimiento.cuidados,
        contenido: 'Contenido de prueba',
        activo: true,
      ),
    ).called(1);
    expect(find.text('Cuidados después del lavado'), findsOneWidget);
  });

  testWidgets('valida título y contenido antes de crear', (tester) async {
    when(() => repo.listar()).thenAnswer((_) async => []);
    await pintar(tester);

    await tester.tap(find.text('Nuevo documento'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Crear documento'));
    await tester.pump();

    expect(find.text('El título es obligatorio'), findsOneWidget);
    expect(find.text('El contenido es obligatorio'), findsOneWidget);
    verifyNever(
      () => repo.crear(
        titulo: any(named: 'titulo'),
        categoria: any(named: 'categoria'),
        contenido: any(named: 'contenido'),
        activo: any(named: 'activo'),
      ),
    );
  });

  testWidgets('edita un documento y permite desactivarlo', (tester) async {
    when(
      () => repo.actualizar(
        id: 'd-1',
        titulo: 'Cuidados después del lavado',
        categoria: CategoriaConocimiento.cuidados,
        contenido: 'No uses productos abrasivos sobre la pintura.',
        activo: false,
      ),
    ).thenAnswer((_) async {});
    await pintar(tester);

    await tester.tap(find.byTooltip('Editar documento').first);
    await tester.pumpAndSettle();
    expect(find.byType(Switch), findsOneWidget);
    await tester.tap(find.byType(Switch));
    await tester.tap(find.text('Guardar cambios'));
    await tester.pumpAndSettle();

    verify(
      () => repo.actualizar(
        id: 'd-1',
        titulo: 'Cuidados después del lavado',
        categoria: CategoriaConocimiento.cuidados,
        contenido: 'No uses productos abrasivos sobre la pintura.',
        activo: false,
      ),
    ).called(1);
  });

  testWidgets('pide confirmación antes de eliminar', (tester) async {
    var cargas = 0;
    when(() => repo.listar()).thenAnswer((_) async {
      cargas++;
      return cargas == 1 ? [cuidados, parqueadero] : [parqueadero];
    });
    when(() => repo.eliminar('d-1')).thenAnswer((_) async {});
    await pintar(tester);

    await tester.tap(find.byTooltip('Eliminar documento').first);
    await tester.pumpAndSettle();
    expect(find.byType(ConfirmDialog), findsOneWidget);
    await tester.tap(find.widgetWithText(FilledButton, 'Eliminar'));
    await tester.pumpAndSettle();

    verify(() => repo.eliminar('d-1')).called(1);
    expect(find.text('Cuidados después del lavado'), findsNothing);
    expect(find.text('Política de parqueadero'), findsOneWidget);
  });

  testWidgets('un error al eliminar no lo sustituye por reintentar la carga', (
    tester,
  ) async {
    when(() => repo.eliminar('d-1')).thenThrow(
      const ApiException(
        statusCode: 500,
        message: 'No se pudo eliminar el documento',
      ),
    );
    await pintar(tester);

    await tester.tap(find.byTooltip('Eliminar documento').first);
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Eliminar'));
    await tester.pumpAndSettle();

    expect(find.text('No se pudo eliminar el documento'), findsOneWidget);
    expect(find.byType(ErrorBanner), findsOneWidget);
    expect(find.text('Reintentar'), findsNothing);
    expect(find.text('Cuidados después del lavado'), findsOneWidget);
    verify(() => repo.eliminar('d-1')).called(1);
    verify(() => repo.listar()).called(1);
  });
}
