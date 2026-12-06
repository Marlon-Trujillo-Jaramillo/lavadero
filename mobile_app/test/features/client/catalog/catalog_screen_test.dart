import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/features/client/booking/application/booking_controller.dart';
import 'package:mobile_app/features/client/catalog/catalog_screen.dart';
import 'package:mobile_app/features/client/client_navigation.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

class MockVehiculoRepository extends Mock implements VehiculoRepository {}

void main() {
  // Inicio premium (spec 023): con animaciones reducidas la escena es una
  // lista quieta y todo aparece tras un pump; con animaciones, la escena fija
  // y el carrusel se montan sin errores de layout.
  Future<void> montar(
    WidgetTester tester, {
    required bool reducir,
    List<Profesional> profesionales = const [],
  }) async {
    final catalog = MockCatalogRepository();
    final scheduling = MockSchedulingRepository();
    final auth = MockAuthRepository();
    when(() => catalog.listarActivos()).thenAnswer(
      (_) async => const [
        ServiceItem(
          id: 's1',
          nombre: 'Lavado full',
          duracionEstimadaMinutos: 45,
          precio: 45000,
          moneda: 'COP',
          activo: true,
        ),
        ServiceItem(
          id: 's2',
          nombre: 'Polichado',
          duracionEstimadaMinutos: 120,
          precio: 150000,
          moneda: 'COP',
          activo: true,
        ),
      ],
    );
    when(() => catalog.listar()).thenAnswer((_) async => []);
    when(() => scheduling.misReservas()).thenAnswer((_) async => []);
    when(() => scheduling.listarSucursales()).thenAnswer(
      (_) async => const [
        Sucursal(id: 'suc1', nombre: 'Principal', capacidadSimultanea: 2),
      ],
    );
    when(
      () => scheduling.listarProfesionales('suc1'),
    ).thenAnswer((_) async => profesionales);
    final vehiculos = MockVehiculoRepository();
    when(() => vehiculos.misVehiculos()).thenAnswer((_) async => []);
    when(() => auth.restoreSession()).thenAnswer((_) async => null);

    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          catalogRepositoryProvider.overrideWithValue(catalog),
          schedulingRepositoryProvider.overrideWithValue(scheduling),
          authRepositoryProvider.overrideWithValue(auth),
          vehiculoRepositoryProvider.overrideWithValue(vehiculos),
        ],
        child: MediaQuery(
          data: MediaQueryData(
            size: const Size(390, 844),
            disableAnimations: reducir,
          ),
          child: MaterialApp(
            theme: LavaderoTheme.light(),
            home: const CatalogScreen(),
          ),
        ),
      ),
    );
    await tester.pump();
  }

  testWidgets('con animaciones reducidas muestra todo tras un solo pump', (
    tester,
  ) async {
    await montar(tester, reducir: true);

    expect(find.text('HOLA'), findsOneWidget);
    expect(find.text('Brillo de agencia'), findsOneWidget);
    expect(find.text('Lavado full'), findsOneWidget);
    expect(find.text('Polichado'), findsOneWidget);
    // La escena sin movimiento: sus cuadros en una lista quieta.
    await tester.scrollUntilVisible(
      find.text('Espuma activa'),
      400,
      scrollable: find.byType(Scrollable).first,
    );
    expect(find.text('Afloja el barro sin rayar la pintura.'), findsOneWidget);
  });

  testWidgets('con animaciones baja hasta el final sin errores', (
    tester,
  ) async {
    await montar(tester, reducir: false);
    expect(find.text('Brillo de agencia'), findsOneWidget);

    await tester.scrollUntilVisible(
      find.text('Reservar ahora'),
      400,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.pump(const Duration(seconds: 1));

    expect(find.text('Reservar ahora'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('la fila de profesionales lleva a reservar con esa persona', (
    tester,
  ) async {
    await montar(
      tester,
      reducir: true,
      profesionales: const [Profesional(id: 'e1', nombre: 'Andrés Cárdenas')],
    );
    await tester.pump();

    await tester.scrollUntilVisible(
      find.text('Andrés Cárdenas'),
      300,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Andrés Cárdenas'));
    await tester.pump();

    final container = ProviderScope.containerOf(
      tester.element(find.byType(CatalogScreen)),
    );
    expect(container.read(profesionalElegidoProvider), 'e1');
    expect(container.read(clienteTabProvider), ClienteTab.reservar);
  });
}
