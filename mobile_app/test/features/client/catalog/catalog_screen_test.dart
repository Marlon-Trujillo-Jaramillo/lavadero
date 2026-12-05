import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/features/client/catalog/catalog_screen.dart';
import 'package:mocktail/mocktail.dart';

class MockCatalogRepository extends Mock implements CatalogRepository {}

class MockSchedulingRepository extends Mock implements SchedulingRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

void main() {
  testWidgets('con animaciones reducidas muestra todo tras un solo pump', (
    tester,
  ) async {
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
    when(() => auth.restoreSession()).thenAnswer((_) async => null);

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          catalogRepositoryProvider.overrideWithValue(catalog),
          schedulingRepositoryProvider.overrideWithValue(scheduling),
          authRepositoryProvider.overrideWithValue(auth),
        ],
        child: MediaQuery(
          data: const MediaQueryData(disableAnimations: true),
          child: MaterialApp(
            theme: LavaderoTheme.light(),
            home: const CatalogScreen(),
          ),
        ),
      ),
    );
    await tester.pump();

    expect(find.text('Hola 👋'), findsOneWidget);
    expect(find.text('Servicios'), findsOneWidget);
    expect(find.text('Lavado full'), findsOneWidget);
    expect(find.text('Polichado'), findsOneWidget);
  });
}
