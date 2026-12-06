import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';
import 'package:mobile_app/features/client/booking/application/booking_controller.dart';
import 'package:mobile_app/features/client/booking/booking_screen.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockVehiculoRepository extends Mock implements VehiculoRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

void main() {
  late MockCatalogRepository catalog;
  late MockSchedulingRepository scheduling;
  late MockVehiculoRepository vehiculos;
  late MockAuthRepository auth;

  const servicio = ServiceItem(
    id: 's1',
    nombre: 'Corte clásico',
    duracionEstimadaMinutos: 30,
    precio: 25000,
    moneda: 'COP',
    activo: true,
  );
  const sucursal = Sucursal(
    id: 'suc1',
    nombre: 'Principal',
    capacidadSimultanea: 2,
  );
  final vehiculo = Vehiculo(
    id: 'v1',
    placa: 'ABC123',
    tipo: TipoVehiculo.automovil,
    creadoEn: DateTime.utc(2026, 12, 1),
  );

  setUp(() {
    catalog = MockCatalogRepository();
    scheduling = MockSchedulingRepository();
    vehiculos = MockVehiculoRepository();
    auth = MockAuthRepository();
    when(() => catalog.listarActivos()).thenAnswer((_) async => [servicio]);
    when(() => catalog.listar()).thenAnswer((_) async => [servicio]);
    when(
      () => scheduling.listarSucursales(),
    ).thenAnswer((_) async => [sucursal]);
    when(() => scheduling.misReservas()).thenAnswer((_) async => []);
    when(() => scheduling.listarProfesionales('suc1')).thenAnswer(
      (_) async => const [Profesional(id: 'e1', nombre: 'Carlos Ruiz')],
    );
    when(
      () => scheduling.horariosLibres(
        sucursalId: any(named: 'sucursalId'),
        servicioId: any(named: 'servicioId'),
        fecha: any(named: 'fecha'),
        empleadoId: any(named: 'empleadoId'),
      ),
    ).thenAnswer((_) async => [DateTime.utc(2099, 1, 1, 15)]);
    when(() => vehiculos.misVehiculos()).thenAnswer((_) async => [vehiculo]);
    when(() => auth.restoreSession()).thenAnswer((_) async => null);
  });

  Future<ProviderContainer> pintar(WidgetTester tester) async {
    final container = ProviderContainer(
      overrides: [
        catalogRepositoryProvider.overrideWithValue(catalog),
        schedulingRepositoryProvider.overrideWithValue(scheduling),
        vehiculoRepositoryProvider.overrideWithValue(vehiculos),
        authRepositoryProvider.overrideWithValue(auth),
        terminosProvider.overrideWithValue(Terminos.barberia),
      ],
    );
    addTearDown(container.dispose);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: const BookingScreen(),
        ),
      ),
    );
    await tester.pumpAndSettle();
    return container;
  }

  testWidgets('barbería no muestra selector ni alta de vehículo', (
    tester,
  ) async {
    await pintar(tester);
    await tester.drag(find.byType(ListView).first, const Offset(0, -600));
    await tester.pumpAndSettle();

    expect(find.text('Vehículo (opcional)', skipOffstage: false), findsNothing);
    expect(find.text('Agregar mi vehículo', skipOffstage: false), findsNothing);
    expect(find.text('ABC123', skipOffstage: false), findsNothing);
    expect(find.text('Cupón (opcional)', skipOffstage: false), findsOneWidget);
  });

  testWidgets('barbería oculta el vehículo aunque venga en la confirmación', (
    tester,
  ) async {
    final container = await pintar(tester);
    final inicio = DateTime.utc(2026, 12, 10, 15);
    when(
      () => scheduling.crear(
        sucursalId: 'suc1',
        servicioId: 's1',
        fechaHoraInicio: inicio,
        vehiculoId: null,
      ),
    ).thenAnswer(
      (_) async => Reserva(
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
      ),
    );

    await container
        .read(bookingControllerProvider.notifier)
        .reservar(
          sucursalId: 'suc1',
          servicioId: 's1',
          fechaHoraInicio: inicio,
        );
    await tester.pumpAndSettle();

    expect(find.text('¡Reserva confirmada!'), findsOneWidget);
    expect(find.text('Vehículo'), findsNothing);
    expect(find.text('ABC123'), findsNothing);
    expect(find.byIcon(Icons.content_cut_rounded), findsOneWidget);
  });

  testWidgets('elegir un profesional pide los horarios con su id', (
    tester,
  ) async {
    final container = await pintar(tester);
    container.read(servicioElegidoProvider.notifier).elegir(servicio);
    await tester.pumpAndSettle();
    await tester.dragUntilVisible(
      find.text('Carlos Ruiz'),
      find.byType(ListView).first,
      const Offset(0, -200),
    );
    expect(find.text('Barbero'), findsOneWidget);
    expect(find.text('Cualquiera'), findsOneWidget);

    await tester.drag(find.byType(ListView).first, const Offset(0, -150));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Carlos Ruiz'));
    await tester.pumpAndSettle();

    verify(
      () => scheduling.horariosLibres(
        sucursalId: 'suc1',
        servicioId: 's1',
        fecha: any(named: 'fecha'),
        empleadoId: 'e1',
      ),
    ).called(1);
  });
}
