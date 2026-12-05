import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/auth/application/auth_controller.dart';
import 'package:mobile_app/features/employee/shifts/shifts_screen.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

void main() {
  late MockCatalogRepository catalog;
  late MockSchedulingRepository scheduling;
  late MockAuthRepository auth;

  final inicio = DateTime.now().add(const Duration(hours: 2));
  final reserva = Reserva(
    id: 'r1',
    sucursalId: 'suc1',
    servicioId: 's1',
    clienteId: 'c1',
    fechaHoraInicio: inicio,
    fechaHoraFin: inicio.add(const Duration(minutes: 30)),
    duracionEstimadaMinutos: 30,
    precio: 25000,
    moneda: 'COP',
    estado: ReservaEstado.pendiente,
    vehiculoId: 'v1',
    vehiculoPlaca: 'ABC123',
  );
  const empleado = UserProfile(
    id: 'u1',
    email: 'empleado@example.com',
    roles: [UserRole.empleado],
    tenantId: 't1',
    sucursalId: 'suc1',
  );

  setUp(() {
    catalog = MockCatalogRepository();
    scheduling = MockSchedulingRepository();
    auth = MockAuthRepository();
    when(() => catalog.listarActivos()).thenAnswer((_) async => []);
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer((_) async => [reserva]);
    when(() => auth.restoreSession()).thenAnswer((_) async => empleado);
  });

  Future<void> pintar(WidgetTester tester, Terminos terminos) async {
    final container = ProviderContainer(
      overrides: [
        catalogRepositoryProvider.overrideWithValue(catalog),
        schedulingRepositoryProvider.overrideWithValue(scheduling),
        authRepositoryProvider.overrideWithValue(auth),
        terminosProvider.overrideWithValue(terminos),
      ],
    );
    addTearDown(container.dispose);
    container.read(authControllerProvider);
    await tester.pump();

    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const ShiftsScreen(),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(seconds: 2));
  }

  testWidgets('barbería oculta la placa y usa el icono de su servicio', (
    tester,
  ) async {
    await pintar(tester, Terminos.barberia);

    expect(find.text('ABC123', skipOffstage: false), findsNothing);
    expect(
      find.byIcon(Icons.directions_car_rounded, skipOffstage: false),
      findsNothing,
    );
    expect(
      find.byIcon(Icons.content_cut_rounded, skipOffstage: false),
      findsOneWidget,
    );
  });

  testWidgets('lavadero conserva la placa de la reserva', (tester) async {
    await pintar(tester, Terminos.lavadero);

    expect(find.text('ABC123', skipOffstage: false), findsOneWidget);
  });
}
