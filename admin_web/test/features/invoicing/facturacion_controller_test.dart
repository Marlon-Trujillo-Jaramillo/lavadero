import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/features/invoicing/application/facturacion_controller.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockFacturacionRepository extends Mock implements FacturacionRepository {}

const _datos = DatosFiscales(
  nit: '900123456-7',
  razonSocial: 'Lavadero S.A.S.',
  resolucion: '18760000001',
  prefijo: 'SETT',
  rangoDesde: 1,
  rangoHasta: 5000,
  siguienteNumero: 1,
  numerosDisponibles: 5000,
  porcentajeIva: 19,
);

ReservaPorFacturar _porFacturar(String id) => ReservaPorFacturar(
  reservaId: id,
  servicio: 'Lavado básico',
  fecha: DateTime(2026, 12, 1, 10),
  precio: 25000,
  moneda: 'COP',
);

Factura _factura(String reservaId) => Factura(
  id: 'f-$reservaId',
  reservaId: reservaId,
  numero: 'SETT1',
  estado: EstadoFactura.aceptada,
  total: 25000,
  iva: 3991.6,
  moneda: 'COP',
  creadaEn: DateTime(2026, 12, 1, 11),
  cufe: 'abc',
);

void main() {
  late MockFacturacionRepository repo;
  late ProviderContainer container;

  FacturacionController controller() =>
      container.read(facturacionControllerProvider.notifier);
  FacturacionState estado() => container.read(facturacionControllerProvider);

  Future<void> iniciar() async {
    container = ProviderContainer(
      overrides: [facturacionRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);
    container.read(facturacionControllerProvider);
    await Future<void>.delayed(Duration.zero);
    await Future<void>.delayed(Duration.zero);
  }

  setUp(() => repo = MockFacturacionRepository());

  test('sin datos fiscales no pide las listas', () async {
    when(() => repo.estado()).thenAnswer(
      (_) async => const EstadoFacturacion(datos: null, proveedor: 'simulado'),
    );

    await iniciar();

    expect(estado().configurada, isFalse);
    expect(estado().estado!.simulado, isTrue);
    verifyNever(() => repo.porFacturar(dias: any(named: 'dias')));
  });

  test('facturar mueve el servicio de "por facturar" a "emitidas"', () async {
    var facturada = false;
    when(() => repo.estado()).thenAnswer(
      (_) async =>
          const EstadoFacturacion(datos: _datos, proveedor: 'simulado'),
    );
    when(
      () => repo.porFacturar(dias: any(named: 'dias')),
    ).thenAnswer((_) async => facturada ? [] : [_porFacturar('r1')]);
    when(
      () => repo.facturas(),
    ).thenAnswer((_) async => facturada ? [_factura('r1')] : []);
    when(() => repo.facturar('r1')).thenAnswer((_) async {
      facturada = true;
      return _factura('r1');
    });

    await iniciar();
    expect(estado().porFacturar, hasLength(1));

    await controller().facturar('r1');

    expect(estado().porFacturar, isEmpty);
    expect(estado().facturas.single.numero, 'SETT1');
    expect(estado().facturando, isEmpty);
  });

  test('un error al facturar queda visible y libera el botón', () async {
    when(() => repo.estado()).thenAnswer(
      (_) async =>
          const EstadoFacturacion(datos: _datos, proveedor: 'simulado'),
    );
    when(
      () => repo.porFacturar(dias: any(named: 'dias')),
    ).thenAnswer((_) async => [_porFacturar('r1')]);
    when(() => repo.facturas()).thenAnswer((_) async => []);
    when(() => repo.facturar('r1')).thenThrow(
      const ApiException(
        message: 'Solo se facturan servicios completados',
        statusCode: 400,
      ),
    );

    await iniciar();
    await controller().facturar('r1');

    expect(estado().errorMessage, 'Solo se facturan servicios completados');
    expect(estado().facturando, isEmpty);
  });

  test('a nombre del cliente envía sus datos al repositorio', () async {
    const ana = ClienteFactura(
      tipoDocumento: TipoDocumentoCliente.cc,
      documento: '1020304050',
      nombre: 'Ana Pérez',
    );
    when(() => repo.estado()).thenAnswer(
      (_) async =>
          const EstadoFacturacion(datos: _datos, proveedor: 'simulado'),
    );
    when(
      () => repo.porFacturar(dias: any(named: 'dias')),
    ).thenAnswer((_) async => [_porFacturar('r1')]);
    when(() => repo.facturas()).thenAnswer((_) async => []);
    when(
      () => repo.facturar('r1', cliente: ana),
    ).thenAnswer((_) async => _factura('r1'));

    await iniciar();
    await controller().facturar('r1', cliente: ana);

    verify(() => repo.facturar('r1', cliente: ana)).called(1);
  });
}
