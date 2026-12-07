import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/app/di/terminos_provider.dart';
import 'package:admin_web/app/session_reset.dart';
import 'package:admin_web/features/assistant/application/conocimiento_controller.dart';
import 'package:admin_web/features/assistant/assistant_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockCrmRepository extends Mock implements CrmRepository {}

class MockAsistenteRepository extends Mock implements AsistenteRepository {}

class MockConocimientoRepository extends Mock
    implements ConocimientoRepository {}

void main() {
  late MockCrmRepository crm;
  late MockAsistenteRepository asistente;
  late MockConocimientoRepository conocimiento;

  setUpAll(() => registerFallbackValue(OrdenClientes.ultimaVisita));

  setUp(() {
    crm = MockCrmRepository();
    asistente = MockAsistenteRepository();
    conocimiento = MockConocimientoRepository();
    when(
      () => crm.clientes(
        segmento: any(named: 'segmento'),
        busqueda: any(named: 'busqueda'),
        orden: any(named: 'orden'),
        pagina: any(named: 'pagina'),
        tamano: any(named: 'tamano'),
      ),
    ).thenAnswer(
      (_) async => PaginaClientes(
        clientes: [
          ClienteCrm(
            id: 'c-1',
            nombre: 'Ana Pérez',
            email: 'ana@example.com',
            visitas: 1,
            gastoTotal: 45000,
            moneda: 'COP',
            vehiculosActivos: 1,
            segmento: SegmentoCliente.nuevo,
          ),
        ],
        total: 1,
        pagina: 0,
        tamano: 25,
        porSegmento: const {SegmentoCliente.nuevo: 1},
      ),
    );
    when(() => conocimiento.listar()).thenAnswer((_) async => []);
  });

  testWidgets('las dos pestañas conservan el simulador y no usan red real', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1200, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          crmRepositoryProvider.overrideWithValue(crm),
          asistenteRepositoryProvider.overrideWithValue(asistente),
          conocimientoRepositoryProvider.overrideWithValue(conocimiento),
          terminosProvider.overrideWithValue(Terminos.lavadero),
        ],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const Scaffold(body: AssistantScreen()),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Simulador'), findsOneWidget);
    expect(find.text('Conocimiento'), findsOneWidget);
    expect(find.text('Prueba tu asistente de WhatsApp'), findsOneWidget);
    await tester.enterText(find.byType(TextField), 'Borrador sin enviar');

    await tester.tap(find.text('Conocimiento'));
    await tester.pumpAndSettle();

    expect(find.text('Nuevo documento'), findsOneWidget);
    verify(() => conocimiento.listar()).called(1);

    await tester.tap(find.text('Simulador'));
    await tester.pumpAndSettle();

    final caja = tester.widget<TextField>(find.byType(TextField));
    expect(caja.controller!.text, 'Borrador sin enviar');
    expect(find.text('Prueba tu asistente de WhatsApp'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  test('la base de conocimiento se descarta al reiniciar la sesión', () async {
    when(() => conocimiento.listar()).thenAnswer(
      (_) async => [
        DocumentoConocimiento(
          id: 'd-1',
          titulo: 'Documento del tenant anterior',
          categoria: CategoriaConocimiento.otro,
          contenido: 'Contenido',
          activo: true,
          fragmentos: 1,
          fragmentosSinVector: 0,
          actualizadoEn: DateTime.utc(2026, 12, 7),
        ),
      ],
    );
    final container = ProviderContainer(
      overrides: [
        conocimientoRepositoryProvider.overrideWithValue(conocimiento),
      ],
    );
    addTearDown(container.dispose);

    container.read(conocimientoControllerProvider);
    await Future<void>.delayed(Duration.zero);
    expect(
      container.read(conocimientoControllerProvider).documentos,
      isNotEmpty,
    );

    reiniciarEstadoDeSesion(container);

    final estado = container.read(conocimientoControllerProvider);
    expect(estado.documentos, isEmpty);
    expect(estado.isLoading, isTrue);
  });
}
