import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/auth/application/auth_controller.dart';
import 'package:mobile_app/features/client/catalog/application/catalog_controller.dart';
import 'package:mobile_app/features/employee/checklist/checklist_screen.dart';
import 'package:mobile_app/features/employee/shifts/application/agenda_controller.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

void main() {
  testWidgets('checklist usa el servicio y el icono de barbería', (
    tester,
  ) async {
    final catalog = MockCatalogRepository();
    final scheduling = MockSchedulingRepository();
    final auth = MockAuthRepository();
    final inicio = DateTime.now().add(const Duration(hours: 1));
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
    );
    when(() => catalog.listarActivos()).thenAnswer((_) async => []);
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer((_) async => [reserva]);
    when(() => auth.restoreSession()).thenAnswer(
      (_) async => const UserProfile(
        id: 'u1',
        email: 'empleado@example.com',
        roles: [UserRole.empleado],
        tenantId: 't1',
        sucursalId: 'suc1',
      ),
    );
    final container = ProviderContainer(
      overrides: [
        catalogRepositoryProvider.overrideWithValue(catalog),
        schedulingRepositoryProvider.overrideWithValue(scheduling),
        authRepositoryProvider.overrideWithValue(auth),
        terminosProvider.overrideWithValue(Terminos.barberia),
      ],
    );
    addTearDown(container.dispose);
    container.read(authControllerProvider);
    await tester.pump();
    container.read(catalogControllerProvider);
    container.read(agendaControllerProvider);
    await tester.pump();

    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const ChecklistScreen(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(
      find.text('Elige un corte y marca cada tarea al terminarla.'),
      findsOneWidget,
    );
    expect(
      find.text('Elige un lavado y marca cada tarea al terminarla.'),
      findsNothing,
    );
    expect(
      find.byIcon(Icons.content_cut_rounded, skipOffstage: false),
      findsOneWidget,
    );
  });
}
