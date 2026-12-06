import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

void main() {
  late MockHttpClientAdapter adapter;
  late EmpleadoRepository repository;

  setUpAll(() => registerFallbackValue(FakeRequestOptions()));

  setUp(() {
    adapter = MockHttpClientAdapter();
    final dio = Dio(
      BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
    )..httpClientAdapter = adapter;
    repository = EmpleadoRepository(dio: dio);
  });

  RequestOptions ultimaPeticion() =>
      verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
          as RequestOptions;

  test(
    'cambiarComision patches the percentage and parses the employee',
    () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody({
          'id': 'e-1',
          'email': 'ana@example.com',
          'nombre': 'Ana',
          'sucursalId': 'suc-1',
          'estado': 'ACTIVO',
          'comisionPorcentaje': 47.5,
        }, 200),
      );

      final empleado = await repository.cambiarComision('e-1', 47.5);

      final peticion = ultimaPeticion();
      expect(peticion.method, 'PATCH');
      expect(peticion.path, '/empleados/e-1/comision');
      expect(peticion.data, {'porcentaje': 47.5});
      expect(empleado.id, 'e-1');
      expect(empleado.comisionPorcentaje, 47.5);
    },
  );

  test('cambiarComision preserves backend validation messages', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody(
        errorBody(
          status: 400,
          error: 'Bad Request',
          message: 'El porcentaje debe estar entre 0 y 100',
          path: '/api/v1/empleados/e-1/comision',
        ),
        400,
      ),
    );

    await expectLater(
      repository.cambiarComision('e-1', 101),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 400)
            .having(
              (e) => e.message,
              'message',
              'El porcentaje debe estar entre 0 y 100',
            ),
      ),
    );
  });
}
