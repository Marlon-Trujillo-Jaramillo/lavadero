import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/app/di/terminos_provider.dart';
import 'package:admin_web/features/dashboard/dashboard_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

void main() {
  testWidgets('con animaciones reducidas muestra todo tras un solo pump', (
    tester,
  ) async {
    final scheduling = MockSchedulingRepository();
    when(
      () => scheduling.resumenVentas(
        desde: any(named: 'desde'),
        hasta: any(named: 'hasta'),
      ),
    ).thenAnswer(
      (_) async => const ResumenVentas(
        ingresosTotales: 50000,
        moneda: 'COP',
        totalReservasCompletadas: 3,
        serviciosMasPedidos: [
          ServicioPopular(
            servicioId: 's1',
            nombreServicio: 'Lavado básico',
            cantidad: 2,
          ),
        ],
      ),
    );

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          schedulingRepositoryProvider.overrideWithValue(scheduling),
          terminosProvider.overrideWithValue(Terminos.lavadero),
        ],
        child: MediaQuery(
          data: const MediaQueryData(disableAnimations: true),
          child: MaterialApp(
            theme: LavaderoTheme.light(),
            home: const Scaffold(body: DashboardScreen()),
          ),
        ),
      ),
    );
    await tester.pump();

    expect(find.text('Ingresos'), findsOneWidget);
    expect(find.text(Formato.moneda(50000, 'COP')), findsWidgets);
    expect(find.text('Ticket promedio'), findsOneWidget);
    expect(find.text('Servicio estrella'), findsOneWidget);
    expect(find.text('Servicios más pedidos'), findsOneWidget);
    expect(find.text('Lavado básico'), findsWidgets);
    // La barra del ranking pinta su parte llena (antes medía 0 de alto).
    final llenas = tester
        .widgetList<FractionallySizedBox>(find.byType(FractionallySizedBox))
        .map((w) => tester.getSize(find.byWidget(w)).height);
    expect(llenas, isNotEmpty);
    expect(llenas.every((alto) => alto > 0), isTrue);
  });
}
