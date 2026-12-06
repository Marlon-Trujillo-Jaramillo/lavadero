import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

Map<String, dynamic> _reservaResponse({
  String? empleadoId = 'e-1',
  String? empleadoNombre = 'Ana',
}) => {
  'id': 'r-1',
  'sucursalId': 'suc-1',
  'servicioId': 'ser-1',
  'clienteId': 'c-1',
  'fechaHoraInicio': '2026-12-05T14:00:00.000Z',
  'fechaHoraFin': '2026-12-05T15:00:00.000Z',
  'duracionEstimadaMinutos': 60,
  'precio': 45000,
  'moneda': 'COP',
  'estado': 'PENDIENTE',
  'vehiculoId': null,
  'vehiculoPlaca': null,
  'promocionId': null,
  'precioLista': null,
  'clienteNombre': null,
  'clienteTelefono': null,
  'empleadoId': empleadoId,
  'empleadoNombre': empleadoNombre,
};

void main() {
  late MockHttpClientAdapter adapter;
  late SchedulingRepository repository;

  setUpAll(() => registerFallbackValue(FakeRequestOptions()));

  setUp(() {
    adapter = MockHttpClientAdapter();
    final dio = Dio(
      BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
    )..httpClientAdapter = adapter;
    repository = SchedulingRepository(dio: dio);
  });

  RequestOptions ultimaPeticion() =>
      verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
          as RequestOptions;

  test(
    'crear sends the optional employee and parses the reservation',
    () async {
      when(
        () => adapter.fetch(any(), any(), any()),
      ).thenAnswer((_) async => jsonResponseBody(_reservaResponse(), 201));

      final reserva = await repository.crear(
        sucursalId: 'suc-1',
        servicioId: 'ser-1',
        fechaHoraInicio: DateTime.utc(2026, 12, 5, 14),
        empleadoId: 'e-1',
      );

      final peticion = ultimaPeticion();
      expect(peticion.method, 'POST');
      expect(peticion.path, '/agenda/reservas');
      expect(peticion.data, {
        'sucursalId': 'suc-1',
        'servicioId': 'ser-1',
        'fechaHoraInicio': '2026-12-05T14:00:00.000Z',
        'empleadoId': 'e-1',
      });
      expect(reserva.empleadoId, 'e-1');
      expect(reserva.empleadoNombre, 'Ana');
    },
  );

  test(
    'listarProfesionales filters by branch and parses public data',
    () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody([
          {'id': 'e-1', 'nombre': 'Ana'},
        ], 200),
      );

      final profesionales = await repository.listarProfesionales('suc-1');

      final peticion = ultimaPeticion();
      expect(peticion.method, 'GET');
      expect(peticion.path, '/agenda/profesionales');
      expect(peticion.queryParameters, {'sucursalId': 'suc-1'});
      expect(profesionales.single.id, 'e-1');
      expect(profesionales.single.nombre, 'Ana');
    },
  );

  test('horariosLibres sends its filters and parses DateTime values', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody([
        '2026-12-05T14:00:00.000Z',
        '2026-12-05T14:30:00.000Z',
      ], 200),
    );

    final horarios = await repository.horariosLibres(
      sucursalId: 'suc-1',
      servicioId: 'ser-1',
      fecha: DateTime(2026, 12, 5, 23),
      empleadoId: 'e-1',
    );

    final peticion = ultimaPeticion();
    expect(peticion.method, 'GET');
    expect(peticion.path, '/agenda/horarios-libres');
    expect(peticion.queryParameters, {
      'sucursalId': 'suc-1',
      'servicioId': 'ser-1',
      'fecha': '2026-12-05',
      'empleadoId': 'e-1',
    });
    expect(horarios, [
      DateTime.utc(2026, 12, 5, 14),
      DateTime.utc(2026, 12, 5, 14, 30),
    ]);
  });

  test('horariosLibres omits an unselected employee', () async {
    when(
      () => adapter.fetch(any(), any(), any()),
    ).thenAnswer((_) async => jsonResponseBody(<String>[], 200));

    await repository.horariosLibres(
      sucursalId: 'suc-1',
      servicioId: 'ser-1',
      fecha: DateTime(2026, 12, 5),
    );

    expect(ultimaPeticion().queryParameters, {
      'sucursalId': 'suc-1',
      'servicioId': 'ser-1',
      'fecha': '2026-12-05',
    });
  });

  test(
    'asignarEmpleado patches the employee and parses the response',
    () async {
      when(
        () => adapter.fetch(any(), any(), any()),
      ).thenAnswer((_) async => jsonResponseBody(_reservaResponse(), 200));

      final reserva = await repository.asignarEmpleado('r-1', 'e-1');

      final peticion = ultimaPeticion();
      expect(peticion.method, 'PATCH');
      expect(peticion.path, '/agenda/reservas/r-1/empleado');
      expect(peticion.data, {'empleadoId': 'e-1'});
      expect(reserva.empleadoId, 'e-1');
    },
  );

  test('asignarEmpleado sends explicit JSON null when clearing', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody(
        _reservaResponse(empleadoId: null, empleadoNombre: null),
        200,
      ),
    );

    final reserva = await repository.asignarEmpleado('r-1', null);

    expect(ultimaPeticion().data, {'empleadoId': null});
    expect(reserva.empleadoId, isNull);
    expect(reserva.empleadoNombre, isNull);
  });

  test(
    'comisiones uses report dates and branch and parses the summary',
    () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody({
          'moneda': 'COP',
          'empleados': [
            {
              'empleadoId': 'e-1',
              'nombre': 'Ana',
              'servicios': 3,
              'ventas': 120000,
              'comision': 54000.5,
            },
          ],
          'serviciosSinAsignar': 2,
          'ventasSinAsignar': 50000,
          'totalComisiones': 54000.5,
        }, 200),
      );

      final resumen = await repository.comisiones(
        desde: DateTime(2026, 12, 1, 12),
        hasta: DateTime(2026, 12, 5, 12),
        sucursalId: 'suc-1',
      );

      final peticion = ultimaPeticion();
      expect(peticion.method, 'GET');
      expect(peticion.path, '/agenda/reportes/comisiones');
      expect(peticion.queryParameters, {
        'desde': '2026-12-01',
        'hasta': '2026-12-05',
        'sucursalId': 'suc-1',
      });
      expect(resumen.empleados.single.nombre, 'Ana');
      expect(resumen.empleados.single.ventas, 120000);
      expect(resumen.ventasSinAsignar, 50000);
      expect(resumen.totalComisiones, 54000.5);
    },
  );

  test('new endpoints preserve backend errors as ApiException', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody(
        errorBody(
          status: 404,
          error: 'Not Found',
          message: 'Sucursal no encontrada',
          path: '/api/v1/agenda/profesionales',
        ),
        404,
      ),
    );

    await expectLater(
      repository.listarProfesionales('suc-1'),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 404)
            .having((e) => e.message, 'message', 'Sucursal no encontrada'),
      ),
    );
  });
}
