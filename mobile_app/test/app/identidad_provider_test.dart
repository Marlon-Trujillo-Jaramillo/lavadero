import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/terminos_provider.dart';

void main() {
  ProviderContainer contenedor(TenantSummary? negocio) {
    final c = ProviderContainer(
      overrides: [negocioActualProvider.overrideWith((ref) async => negocio)],
    );
    addTearDown(c.dispose);
    return c;
  }

  test('negocio barbería: tema Navaja, siempre oscuro', () async {
    final c = contenedor(
      const TenantSummary(
        id: 't1',
        slug: 'b',
        nombre: 'B',
        vertical: Vertical.barberia,
      ),
    );
    await c.read(negocioActualProvider.future);
    final tema = c.read(temaProvider);
    expect(tema.modo, ThemeMode.dark);
    expect(tema.oscuro.colorScheme.primary, NavajaColors.laton);
    expect(
      tema.oscuro.extension<IdentidadVisual>()!.vertical,
      Vertical.barberia,
    );
    expect(c.read(terminosProvider), Terminos.de(Vertical.barberia));
  });

  test('sin sesión: vuelve a la vertical de compilación', () async {
    final c = contenedor(null);
    await c.read(negocioActualProvider.future);
    expect(c.read(verticalActualProvider), Vertical.deCompilacion);
    expect(
      c.read(temaProvider).claro.extension<IdentidadVisual>()!.vertical,
      Vertical.deCompilacion,
    );
  });
}
