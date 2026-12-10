import 'dart:async';

import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/app/di/terminos_provider.dart';
import 'package:admin_web/features/agenda/agenda_screen.dart';
import 'package:admin_web/features/branches/branches_screen.dart';
import 'package:admin_web/features/catalog_pricing/catalog_pricing_screen.dart';
import 'package:admin_web/features/crm/crm_screen.dart';
import 'package:admin_web/features/employees/employees_screen.dart';
import 'package:admin_web/features/inventory/application/inventory_controller.dart';
import 'package:admin_web/features/inventory/inventory_screen.dart';
import 'package:admin_web/features/promotions/application/promotions_controller.dart';
import 'package:admin_web/features/promotions/promotions_screen.dart';
import 'package:admin_web/features/reports/reports_screen.dart';
import 'package:admin_web/features/subscription/subscription_screen.dart';
import 'package:admin_web/features/tenant_admin/tenant_admin_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockEmpleadoRepository extends Mock implements EmpleadoRepository {}

class MockTenantRepository extends Mock implements TenantRepository {}

class MockPagoRepository extends Mock implements PagoRepository {}

class MockCrmRepository extends Mock implements CrmRepository {}

class MockPromocionRepository extends Mock implements PromocionRepository {}

class MockInventarioRepository extends Mock implements InventarioRepository {}

/// Pinta cada pantalla del panel con datos de ejemplo, en ancho de escritorio y en angosto, para
/// detectar errores de layout (overflow, viewports sin alto, intrínsecos) que los tests de
/// controller no ven.
void main() {
  final hoy = DateTime.now();
  const sucursal = Sucursal(
    id: 'b1',
    nombre: 'Sede Centro',
    direccion: 'Calle 10 # 5-20',
    capacidadSimultanea: 3,
  );
  const servicio = ServiceItem(
    id: 's1',
    nombre: 'Lavado full',
    descripcion: 'Exterior, interior y aspirado',
    duracionEstimadaMinutos: 45,
    precio: 45000,
    moneda: 'COP',
    activo: true,
  );
  const servicioInactivo = ServiceItem(
    id: 's2',
    nombre: 'Polichado',
    duracionEstimadaMinutos: 120,
    precio: 150000,
    moneda: 'COP',
    activo: false,
  );
  Reserva reserva(
    String id,
    int hora,
    ReservaEstado estado, {
    String? telefono,
  }) => Reserva(
    id: id,
    sucursalId: 'b1',
    servicioId: 's1',
    clienteId: 'c1',
    fechaHoraInicio: DateTime(hoy.year, hoy.month, hoy.day, hora),
    fechaHoraFin: DateTime(hoy.year, hoy.month, hoy.day, hora, 45),
    duracionEstimadaMinutos: 45,
    precio: 45000,
    moneda: 'COP',
    estado: estado,
    clienteNombre: 'Ana Pérez',
    clienteTelefono: telefono,
    vehiculoId: 'v1',
    vehiculoPlaca: 'ABC123',
  );
  const planes = [
    SubscriptionPlan(
      id: 'p1',
      nombre: 'Básico',
      precio: 49000,
      moneda: 'COP',
      maxSucursales: 1,
      maxEmpleados: 3,
      features: ['Agenda', 'Catálogo'],
    ),
    SubscriptionPlan(
      id: 'p2',
      nombre: 'Pro',
      precio: 99000,
      moneda: 'COP',
      maxSucursales: 3,
      maxEmpleados: 10,
      features: ['Agenda', 'Catálogo', 'Reportes avanzados'],
    ),
    SubscriptionPlan(
      id: 'p3',
      nombre: 'Empresa',
      precio: 199000,
      moneda: 'COP',
      maxSucursales: 10,
      maxEmpleados: 50,
      features: [],
    ),
  ];

  late MockSchedulingRepository scheduling;
  late MockCatalogRepository catalog;
  late MockEmpleadoRepository empleados;
  late MockTenantRepository tenants;
  late MockPagoRepository pagos;
  late MockCrmRepository crm;
  late MockPromocionRepository promociones;
  late MockInventarioRepository inventario;

  setUpAll(() {
    registerFallbackValue(DateTime(2026));
    registerFallbackValue(OrdenClientes.ultimaVisita);
  });

  setUp(() {
    scheduling = MockSchedulingRepository();
    catalog = MockCatalogRepository();
    empleados = MockEmpleadoRepository();
    tenants = MockTenantRepository();
    pagos = MockPagoRepository();
    inventario = MockInventarioRepository();
    when(
      () => inventario.insumos(sucursalId: any(named: 'sucursalId')),
    ).thenAnswer(
      (_) async => const [
        InsumoStock(
          id: 'i1',
          nombre: 'Shampoo neutro concentrado de nombre largo',
          unidad: UnidadMedida.ml,
          costoUnitario: 12.3456,
          moneda: 'COP',
          sucursalId: 'b1',
          cantidad: -1250.5,
          minimo: 500,
          bajoMinimo: true,
        ),
      ],
    );
    when(() => inventario.costos()).thenAnswer((_) async => const []);
    promociones = MockPromocionRepository();
    when(() => promociones.listar()).thenAnswer(
      (_) async => [
        Promocion(
          id: 'p1',
          nombre: 'Mañanas de semana con un nombre largo de campaña',
          tipo: TipoPromocion.horario,
          tipoDescuento: TipoDescuento.porcentaje,
          valorDescuento: 20,
          dias: DiaSemana.values,
          horaDesde: '08:00:00',
          horaHasta: '11:00:00',
          vigenteDesde: hoy.subtract(const Duration(days: 3)),
          vigenteHasta: hoy.add(const Duration(days: 30)),
          usos: 120,
          activa: true,
          reservas: 120,
          completadas: 110,
          ingresos: 4950000,
          descuentoOtorgado: 1237500,
        ),
      ],
    );
    crm = MockCrmRepository();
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
            id: 'c1',
            nombre: 'Laura Ríos con un nombre bastante largo para la fila',
            email: 'laura.rios.con.correo.largo@example.com',
            visitas: 7,
            gastoTotal: 315000,
            moneda: 'COP',
            primeraVisita: hoy.subtract(const Duration(days: 120)),
            ultimaVisita: hoy.subtract(const Duration(days: 75)),
            vehiculosActivos: 2,
            segmento: SegmentoCliente.enRiesgo,
          ),
        ],
        total: 40,
        pagina: 0,
        tamano: 25,
        porSegmento: const {
          SegmentoCliente.enRiesgo: 12,
          SegmentoCliente.frecuente: 8,
          SegmentoCliente.nuevo: 20,
        },
      ),
    );
    when(
      () => scheduling.listarSucursales(),
    ).thenAnswer((_) async => const [sucursal]);
    when(
      () => scheduling.listarProfesionales(any()),
    ).thenAnswer((_) async => const <Profesional>[]);
    when(
      () => scheduling.agendaDelDia(
        sucursalId: any(named: 'sucursalId'),
        fecha: any(named: 'fecha'),
      ),
    ).thenAnswer(
      (_) async => [
        reserva('r1', 9, ReservaEstado.completada),
        reserva('r2', 9, ReservaEstado.enProgreso),
        reserva('r3', 11, ReservaEstado.pendiente, telefono: '3001234567'),
        reserva('r4', 15, ReservaEstado.cancelada),
      ],
    );
    when(
      () => scheduling.resumenVentas(
        desde: any(named: 'desde'),
        hasta: any(named: 'hasta'),
      ),
    ).thenAnswer(
      (_) async => const ResumenVentas(
        ingresosTotales: 1250000,
        moneda: 'COP',
        totalReservasCompletadas: 28,
        serviciosMasPedidos: [
          ServicioPopular(
            servicioId: 's1',
            nombreServicio: 'Lavado full',
            cantidad: 20,
          ),
        ],
      ),
    );
    when(
      () => scheduling.resumenFinanciero(
        desde: any(named: 'desde'),
        hasta: any(named: 'hasta'),
      ),
    ).thenAnswer(
      (_) async => const ResumenFinanciero(
        ingresos: 1250000,
        gastos: 300000,
        utilidad: 950000,
        moneda: 'COP',
      ),
    );
    when(
      () => scheduling.listarGastos(
        desde: any(named: 'desde'),
        hasta: any(named: 'hasta'),
      ),
    ).thenAnswer((_) async => const <Gasto>[]);
    when(
      () => scheduling.comisiones(
        desde: any(named: 'desde'),
        hasta: any(named: 'hasta'),
      ),
    ).thenAnswer(
      (_) async => const ResumenComisiones(
        moneda: 'COP',
        empleados: [],
        serviciosSinAsignar: 0,
        ventasSinAsignar: 0,
        totalComisiones: 0,
      ),
    );
    when(
      () => catalog.listar(),
    ).thenAnswer((_) async => const [servicio, servicioInactivo]);
    when(() => empleados.listar()).thenAnswer(
      (_) async => const [
        Empleado(
          id: 'e1',
          email: 'ana@lavadero.co',
          nombre: 'Ana Gómez',
          sucursalId: 'b1',
          estado: 'ACTIVO',
        ),
        Empleado(
          id: 'e2',
          email: 'luis@lavadero.co',
          nombre: 'Luis Pérez',
          estado: 'BLOQUEADO',
        ),
      ],
    );
    when(() => tenants.listarPlanes()).thenAnswer((_) async => planes);
    when(
      () => tenants.listarPlanesDisponibles(),
    ).thenAnswer((_) async => planes);
    when(() => tenants.search(any())).thenAnswer(
      (_) async => const [
        TenantSummary(
          id: 't1',
          slug: 'lavadero-centro',
          nombre: 'Lavadero Centro',
        ),
      ],
    );
    when(() => pagos.listar()).thenAnswer(
      (_) async => [
        Pago(
          id: 'g1',
          subscriptionPlanId: 'p2',
          monto: 99000,
          moneda: 'COP',
          referencia: 'LAV-123',
          estado: PagoEstado.aprobado,
          creadoEn: DateTime(2026, 9, 1, 10),
        ),
      ],
    );
  });

  Future<void> pintar(
    WidgetTester tester,
    Widget screen,
    Size size, {
    Terminos terminos = Terminos.lavadero,
  }) async {
    tester.view.physicalSize = size;
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          negocioActualProvider.overrideWith((ref) async => null),
          terminosProvider.overrideWithValue(terminos),
          schedulingRepositoryProvider.overrideWithValue(scheduling),
          catalogRepositoryProvider.overrideWithValue(catalog),
          empleadoRepositoryProvider.overrideWithValue(empleados),
          tenantRepositoryProvider.overrideWithValue(tenants),
          pagoRepositoryProvider.overrideWithValue(pagos),
          crmRepositoryProvider.overrideWithValue(crm),
          promocionRepositoryProvider.overrideWithValue(promociones),
          inventarioRepositoryProvider.overrideWithValue(inventario),
          puedeGestionarInventarioProvider.overrideWithValue(true),
          puedeGestionarPromocionesProvider.overrideWithValue(true),
          abrirUrlExternaProvider.overrideWithValue((_) async => true),
        ],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: Scaffold(body: screen),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));
    await tester.pump(const Duration(seconds: 1));
  }

  const tamanios = {'escritorio': Size(1440, 1000), 'angosto': Size(700, 1000)};

  final pantallas = <String, (Widget, String)>{
    'agenda': (const AgendaScreen(), 'Iniciar'),
    'empleados': (const EmployeesScreen(), 'Ana Gómez'),
    'sucursales': (const BranchesScreen(), 'Sede Centro'),
    'catálogo': (const CatalogPricingScreen(), r'$45.000'),
    'reportes': (const ReportsScreen(), '7 días'),
    'tenants': (const TenantAdminScreen(), 'Planes de suscripción'),
    'suscripción': (const SubscriptionScreen(), 'Pagar con Wompi'),
    'crm': (const CrmScreen(), 'Clientes en riesgo'),
    'promociones': (const PromotionsScreen(), 'Nueva promoción'),
    'inventario': (const InventoryScreen(), 'Reponer'),
  };

  for (final pantalla in pantallas.entries) {
    for (final tamanio in tamanios.entries) {
      testWidgets('${pantalla.key} se pinta sin errores (${tamanio.key})', (
        tester,
      ) async {
        await pintar(tester, pantalla.value.$1, tamanio.value);
        expect(tester.takeException(), isNull);
        expect(find.text(pantalla.value.$2), findsWidgets);
      });
    }
  }

  testWidgets('reportes a 390 px usa etiquetas cortas en el selector', (
    tester,
  ) async {
    await pintar(tester, const ReportsScreen(), const Size(390, 1000));
    expect(tester.takeException(), isNull);
    expect(find.text('30 d'), findsOneWidget);
    expect(find.text('Personalizado'), findsNothing);
    expect(find.byTooltip('Personalizado'), findsOneWidget);
  });

  for (final pantalla in pantallas.entries) {
    testWidgets('${pantalla.key} muestra su estado de carga sin errores', (
      tester,
    ) async {
      final nunca = Completer<Never>().future;
      when(() => scheduling.listarSucursales()).thenAnswer((_) => nunca);
      when(
        () => scheduling.resumenVentas(
          desde: any(named: 'desde'),
          hasta: any(named: 'hasta'),
        ),
      ).thenAnswer((_) => nunca);
      when(
        () => scheduling.resumenFinanciero(
          desde: any(named: 'desde'),
          hasta: any(named: 'hasta'),
        ),
      ).thenAnswer((_) => nunca);
      when(
        () => scheduling.listarGastos(
          desde: any(named: 'desde'),
          hasta: any(named: 'hasta'),
        ),
      ).thenAnswer((_) => nunca);
      when(() => catalog.listar()).thenAnswer((_) => nunca);
      when(() => empleados.listar()).thenAnswer((_) => nunca);
      when(() => tenants.listarPlanes()).thenAnswer((_) => nunca);
      when(() => tenants.listarPlanesDisponibles()).thenAnswer((_) => nunca);
      when(() => tenants.search(any())).thenAnswer((_) => nunca);
      when(() => pagos.listar()).thenAnswer((_) => nunca);
      when(() => promociones.listar()).thenAnswer((_) => nunca);
      when(
        () => inventario.insumos(sucursalId: any(named: 'sucursalId')),
      ).thenAnswer((_) => Completer<List<InsumoStock>>().future);
      when(
        () => crm.clientes(
          segmento: any(named: 'segmento'),
          busqueda: any(named: 'busqueda'),
          orden: any(named: 'orden'),
          pagina: any(named: 'pagina'),
          tamano: any(named: 'tamano'),
        ),
      ).thenAnswer((_) => Completer<PaginaClientes>().future);

      await pintar(tester, pantalla.value.$1, tamanios['escritorio']!);
      expect(tester.takeException(), isNull);
    });

    testWidgets('${pantalla.key} muestra su error sin errores de layout', (
      tester,
    ) async {
      const fallo = ApiException(message: 'Servidor caído', statusCode: 500);
      when(() => scheduling.listarSucursales()).thenThrow(fallo);
      when(
        () => scheduling.resumenVentas(
          desde: any(named: 'desde'),
          hasta: any(named: 'hasta'),
        ),
      ).thenThrow(fallo);
      when(() => catalog.listar()).thenThrow(fallo);
      when(() => empleados.listar()).thenThrow(fallo);
      when(() => tenants.listarPlanes()).thenThrow(fallo);
      when(() => tenants.listarPlanesDisponibles()).thenThrow(fallo);
      when(() => tenants.search(any())).thenThrow(fallo);
      when(() => pagos.listar()).thenThrow(fallo);
      when(() => promociones.listar()).thenThrow(fallo);
      when(
        () => inventario.insumos(sucursalId: any(named: 'sucursalId')),
      ).thenThrow(fallo);
      when(
        () => crm.clientes(
          segmento: any(named: 'segmento'),
          busqueda: any(named: 'busqueda'),
          orden: any(named: 'orden'),
          pagina: any(named: 'pagina'),
          tamano: any(named: 'tamano'),
        ),
      ).thenThrow(fallo);

      await pintar(tester, pantalla.value.$1, tamanios['angosto']!);
      expect(tester.takeException(), isNull);
      expect(find.text('Servidor caído'), findsWidgets);
    });
  }

  testWidgets('agenda: cancelar pide confirmación antes de llamar al backend', (
    tester,
  ) async {
    await pintar(tester, const AgendaScreen(), tamanios['escritorio']!);
    await tester.tap(find.byTooltip('Cancelar reserva'));
    await tester.pumpAndSettle();
    expect(find.text('¿Cancelar esta reserva?'), findsOneWidget);

    await tester.tap(find.text('Volver'));
    await tester.pumpAndSettle();
    verifyNever(() => scheduling.cancelar(any()));
  });

  testWidgets(
    'agenda: "Avisar por WhatsApp" solo en reservas con teléfono válido',
    (tester) async {
      await pintar(tester, const AgendaScreen(), tamanios['escritorio']!);
      // Solo r3 tiene teléfono; las otras tres reservas no muestran la acción.
      expect(find.byTooltip('Avisar por WhatsApp'), findsOneWidget);
    },
  );

  for (final size in [const Size(1920, 1080), const Size(390, 844)]) {
    testWidgets('agenda de barbería oculta vehículos ($size)', (tester) async {
      await pintar(
        tester,
        const AgendaScreen(),
        size,
        terminos: Terminos.barberia,
      );

      expect(find.text('ABC123', skipOffstage: false), findsNothing);
      expect(find.byIcon(Icons.directions_car_rounded), findsNothing);
      expect(tester.takeException(), isNull);
    });

    testWidgets('sucursales de barbería usan iconos de cliente ($size)', (
      tester,
    ) async {
      await pintar(
        tester,
        const BranchesScreen(),
        size,
        terminos: Terminos.barberia,
      );

      expect(find.byIcon(Icons.person_rounded), findsNWidgets(3));
      expect(find.byIcon(Icons.directions_car_rounded), findsNothing);
      expect(tester.takeException(), isNull);
    });
  }

  testWidgets('suscripción: "Pagar con Wompi" inicia el pago del plan', (
    tester,
  ) async {
    when(
      () => pagos.iniciarPagoSuscripcion(
        subscriptionPlanId: any(named: 'subscriptionPlanId'),
      ),
    ).thenAnswer(
      (_) async => const CheckoutPago(
        pagoId: 'g2',
        urlCheckout: 'https://checkout.wompi.co/p/',
        llavePublica: 'pub',
        referencia: 'LAV-2',
        montoEnCentavos: 4900000,
        moneda: 'COP',
        firmaIntegridad: 'f',
      ),
    );
    await pintar(tester, const SubscriptionScreen(), tamanios['escritorio']!);
    await tester.tap(find.text('Pagar con Wompi').first);
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));

    verify(
      () => pagos.iniciarPagoSuscripcion(subscriptionPlanId: 'p1'),
    ).called(1);
  });
}
