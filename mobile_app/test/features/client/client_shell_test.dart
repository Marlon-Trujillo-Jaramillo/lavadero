import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/client/client_shell.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

class MockVehiculoRepository extends Mock implements VehiculoRepository {}

void main() {
  late MockCatalogRepository catalog;
  late MockSchedulingRepository scheduling;
  late MockAuthRepository auth;
  late MockVehiculoRepository vehiculos;

  setUp(() {
    catalog = MockCatalogRepository();
    scheduling = MockSchedulingRepository();
    auth = MockAuthRepository();
    vehiculos = MockVehiculoRepository();
    when(() => vehiculos.misVehiculos()).thenAnswer((_) async => []);
    when(() => catalog.listarActivos()).thenAnswer((_) async => []);
    when(() => catalog.listar()).thenAnswer((_) async => []);
    when(() => scheduling.misReservas()).thenAnswer((_) async => []);
    when(() => scheduling.listarSucursales()).thenAnswer((_) async => []);
    when(() => auth.restoreSession()).thenAnswer((_) async => null);
  });

  Future<void> pintar(WidgetTester tester, Terminos terminos) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          catalogRepositoryProvider.overrideWithValue(catalog),
          schedulingRepositoryProvider.overrideWithValue(scheduling),
          authRepositoryProvider.overrideWithValue(auth),
          vehiculoRepositoryProvider.overrideWithValue(vehiculos),
          terminosProvider.overrideWithValue(terminos),
        ],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const ClienteShell(),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('barbería oculta vehículos y conserva el destino de cada tab', (
    tester,
  ) async {
    await pintar(tester, Terminos.barberia);

    final navigation = tester.widget<NavigationBar>(find.byType(NavigationBar));
    expect(navigation.destinations, hasLength(3));
    expect(find.text('Vehículos'), findsNothing);

    await tester.tap(find.text('Mis reservas'));
    await tester.pumpAndSettle();

    expect(find.text('Tu historial de cortes'), findsOneWidget);
    expect(find.text('Vehículos'), findsNothing);
  });

  testWidgets('lavadero conserva la pestaña de vehículos', (tester) async {
    await pintar(tester, Terminos.lavadero);

    expect(find.text('Vehículos'), findsOneWidget);
    expect(
      tester.widget<NavigationBar>(find.byType(NavigationBar)).destinations,
      hasLength(4),
    );
  });
}
