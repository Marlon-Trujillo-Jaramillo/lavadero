import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/auth/application/auth_controller.dart';
import 'package:mobile_app/features/client/catalog/application/catalog_controller.dart';
import 'package:mobile_app/features/employee/checklist/checklist_screen.dart';
import 'package:mobile_app/features/employee/incidents/application/incidents_controller.dart';
import 'package:mobile_app/features/employee/incidents/incidents_screen.dart';
import 'package:mobile_app/features/employee/shifts/application/agenda_controller.dart';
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
  final incidenciaVehiculo = Incidencia(
    id: 'i1',
    sucursalId: 'suc1',
    categoria: IncidenciaCategoria.danioVehiculo,
    descripcion: 'Rayón en la puerta',
    creadoEn: DateTime.utc(2026, 12, 5, 10),
  );

  setUp(() {
    catalog = MockCatalogRepository();
    scheduling = MockSchedulingRepository();
    auth = MockAuthRepository();
    when(() => catalog.listarActivos()).thenAnswer((_) async => []);
    when(() => catalog.listar()).thenAnswer((_) async => []);
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer((_) async => []);
    when(() => scheduling.misIncidencias()).thenAnswer((_) async => []);
    when(() => auth.restoreSession()).thenAnswer(
      (_) async => UserProfile(
        id: 'u1',
        email: 'empleado@example.com',
        roles: [UserRole.empleado],
        sucursalId: 'suc1',
      ),
    );
  });

  Future<void> pintar(
    WidgetTester tester,
    Widget home, {
    Terminos terminos = Terminos.barberia,
  }) async {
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
    container.read(catalogControllerProvider);
    container.read(agendaControllerProvider);
    container.read(incidentsControllerProvider);
    await tester.pump();

    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(theme: LavaderoTheme.light(), home: home),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('turnos de barbería ocultan placa e iconos de vehículo', (
    tester,
  ) async {
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer((_) async => [reserva]);

    await pintar(tester, const ShiftsScreen());

    expect(find.text('ABC123'), findsNothing);
    expect(find.byIcon(Icons.directions_car_rounded), findsNothing);
    expect(find.byIcon(Icons.content_cut_rounded), findsOneWidget);
  });

  testWidgets('incidencias de barbería ocultan las de daño al vehículo', (
    tester,
  ) async {
    when(() => scheduling.misIncidencias()).thenAnswer(
      (_) async => [
        incidenciaVehiculo,
        Incidencia(
          id: 'i2',
          sucursalId: 'suc1',
          categoria: IncidenciaCategoria.otro,
          descripcion: 'Cliente insatisfecho',
          creadoEn: DateTime.utc(2026, 12, 5, 11),
        ),
      ],
    );

    await pintar(tester, const IncidentsScreen());

    expect(find.text('Daño al vehículo'), findsNothing);
    expect(find.text('Rayón en la puerta'), findsNothing);
    expect(find.text('Cliente insatisfecho'), findsOneWidget);

    await tester.tap(find.text('Reportar'));
    await tester.pumpAndSettle();
    expect(find.text('Daño al vehículo'), findsNothing);
  });

  testWidgets('incidencias de lavadero reemplazan el icono de choque', (
    tester,
  ) async {
    when(
      () => scheduling.misIncidencias(),
    ).thenAnswer((_) async => [incidenciaVehiculo]);

    await pintar(tester, const IncidentsScreen(), terminos: Terminos.lavadero);

    expect(find.text('Rayón en la puerta'), findsOneWidget);
    expect(find.byIcon(Icons.report_problem_rounded), findsOneWidget);
    expect(find.byIcon(Icons.car_crash_rounded), findsNothing);
  });

  testWidgets('checklist nombra el servicio de la vertical', (tester) async {
    await pintar(tester, const ChecklistScreen());

    expect(
      find.text('Elige un corte y marca cada tarea al terminarla.'),
      findsOneWidget,
    );
    expect(
      find.text('Elige un lavado y marca cada tarea al terminarla.'),
      findsNothing,
    );
  });
}
