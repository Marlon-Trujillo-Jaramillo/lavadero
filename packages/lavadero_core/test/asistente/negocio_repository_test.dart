import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

void main() {
  late MockHttpClientAdapter adapter;
  late NegocioRepository repository;

  setUpAll(() => registerFallbackValue(FakeRequestOptions()));

  setUp(() {
    adapter = MockHttpClientAdapter();
    final dio = Dio(
      BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
    )..httpClientAdapter = adapter;
    repository = NegocioRepository(dio: dio);
  });

  test('preguntar envía la pregunta recortada y lee la respuesta', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody({
        'texto': 'Mañana hay 3 servicios.\n• 2 lavados\n• 1 pulido',
        'areas': ['agenda', 'inventario'],
        'motor': 'grafo',
        'fueraDeAlcance': false,
      }, 200),
    );

    final respuesta = await repository.preguntar(
      '  ¿Cómo va la agenda de mañana?  ',
    );

    final peticion =
        verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
            as RequestOptions;
    expect(peticion.method, 'POST');
    expect(peticion.path, '/asistente/negocio');
    expect(peticion.data, {'pregunta': '¿Cómo va la agenda de mañana?'});
    expect(respuesta.texto, 'Mañana hay 3 servicios.\n• 2 lavados\n• 1 pulido');
    expect(respuesta.areas, ['agenda', 'inventario']);
    expect(respuesta.motor, 'grafo');
    expect(respuesta.fueraDeAlcance, isFalse);
  });

  test('traduce el error de Dio a ApiException', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody(
        errorBody(
          status: 400,
          error: 'Bad Request',
          message: 'La pregunta no es válida',
          path: '/api/v1/asistente/negocio',
        ),
        400,
      ),
    );

    await expectLater(
      repository.preguntar('hola'),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 400)
            .having((e) => e.message, 'message', 'La pregunta no es válida'),
      ),
    );
  });
}
