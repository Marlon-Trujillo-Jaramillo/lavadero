import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/auth/application/auth_controller.dart';
import 'package:mobile_app/features/employee/incidents/application/incidents_controller.dart';
import 'package:mobile_app/features/employee/incidents/incidents_screen.dart';
import 'package:mobile_app/features/employee/shifts/application/agenda_controller.dart';
import 'package:mocktail/mocktail.dart';

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

void main() {
  late MockSchedulingRepository scheduling;
  late MockAuthRepository auth;

  final danoVehiculo = Incidencia(
    id: 'i1',
    sucursalId: 'suc1',
    categoria: IncidenciaCategoria.danioVehiculo,
    descripcion: 'Rayón en la puerta',
    creadoEn: DateTime.utc(2026, 12, 5, 10),
  );
  final otra = Incidencia(
    id: 'i2',
    sucursalId: 'suc1',
    categoria: IncidenciaCategoria.otro,
    descripcion: 'Cliente insatisfecho',
    creadoEn: DateTime.utc(2026, 12, 5, 11),
  );

  setUp(() {
    scheduling = MockSchedulingRepository();
    auth = MockAuthRepository();
    when(() => scheduling.misIncidencias()).thenAnswer((_) async => []);
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer((_) async => []);
    when(() => auth.restoreSession()).thenAnswer(
      (_) async => const UserProfile(
        id: 'u1',
        email: 'empleado@example.com',
        roles: [UserRole.empleado],
        tenantId: 't1',
        sucursalId: 'suc1',
      ),
    );
  });

  Future<void> pintar(
    WidgetTester tester, {
    Terminos terminos = Terminos.barberia,
  }) async {
    final container = ProviderContainer(
      overrides: [
        schedulingRepositoryProvider.overrideWithValue(scheduling),
        authRepositoryProvider.overrideWithValue(auth),
        terminosProvider.overrideWithValue(terminos),
      ],
    );
    addTearDown(container.dispose);
    container.read(authControllerProvider);
    await tester.pump();
    container.read(agendaControllerProvider);
    container.read(incidentsControllerProvider);
    await tester.pump();

    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const IncidentsScreen(),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('barbería oculta datos y opciones de daño al vehículo', (
    tester,
  ) async {
    when(
      () => scheduling.misIncidencias(),
    ).thenAnswer((_) async => [danoVehiculo, otra]);

    await pintar(tester);

    expect(find.text('Daño al vehículo'), findsNothing);
    expect(find.text('Rayón en la puerta'), findsNothing);
    expect(find.text('Cliente insatisfecho'), findsOneWidget);

    await tester.tap(find.text('Reportar'));
    await tester.pumpAndSettle();

    expect(find.text('Daño al vehículo'), findsNothing);
    expect(find.text('Cliente ausente'), findsOneWidget);
  });

  testWidgets('lavadero muestra daño al vehículo con icono de incidencia', (
    tester,
  ) async {
    when(
      () => scheduling.misIncidencias(),
    ).thenAnswer((_) async => [danoVehiculo]);

    await pintar(tester, terminos: Terminos.lavadero);

    expect(find.text('Rayón en la puerta'), findsOneWidget);
    expect(find.byIcon(Icons.report_problem_rounded), findsOneWidget);
    expect(find.byIcon(Icons.car_crash_rounded), findsNothing);
  });
}
