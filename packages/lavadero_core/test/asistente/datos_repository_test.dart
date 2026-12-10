import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

void main() {
  late MockHttpClientAdapter adapter;
  late DatosRepository repository;

  setUpAll(() => registerFallbackValue(FakeRequestOptions()));

  setUp(() {
    adapter = MockHttpClientAdapter();
    final dio = Dio(
      BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
    )..httpClientAdapter = adapter;
    repository = DatosRepository(dio: dio);
  });

  test(
    'preguntar envía la pregunta y lee número, entero, null y texto',
    () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody({
          'tipo': 'resultado',
          'titulo': 'Ventas por servicio',
          'columnas': ['servicio', 'total', 'cantidad', 'nota'],
          'tipos': ['texto', 'decimal', 'entero', 'texto'],
          'filas': [
            ['Lavado', 125000.5, 3, null],
            ['Pulido', 80000, 1, 'ok'],
          ],
          'sql': 'SELECT 1',
          'truncado': true,
          'mensaje': null,
        }, 200),
      );

      final respuesta = await repository.preguntar('  ¿Cuánto vendí?  ');

      final peticion =
          verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
              as RequestOptions;
      expect(peticion.method, 'POST');
      expect(peticion.path, '/asistente/datos/preguntas');
      expect(peticion.data, {'pregunta': '¿Cuánto vendí?'});
      expect(respuesta.esResultado, isTrue);
      expect(respuesta.titulo, 'Ventas por servicio');
      expect(respuesta.columnas, ['servicio', 'total', 'cantidad', 'nota']);
      expect(respuesta.tipos, ['texto', 'decimal', 'entero', 'texto']);
      expect(respuesta.filas.first, ['Lavado', 125000.5, 3, null]);
      expect(respuesta.filas.first[1], isA<double>());
      expect(respuesta.filas.first[2], isA<int>());
      expect(respuesta.filas.last.last, 'ok');
      expect(respuesta.sql, 'SELECT 1');
      expect(respuesta.truncado, isTrue);
      expect(respuesta.mensaje, isNull);
    },
  );

  test('lee una respuesta sin datos', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody({
        'tipo': 'no_pude',
        'titulo': null,
        'columnas': <String>[],
        'filas': <List<Object?>>[],
        'sql': null,
        'truncado': false,
        'mensaje': 'No pude responder eso.',
      }, 200),
    );

    final respuesta = await repository.preguntar('algo');

    expect(respuesta.esResultado, isFalse);
    expect(respuesta.filas, isEmpty);
    expect(respuesta.mensaje, 'No pude responder eso.');
  });

  test('traduce el error de Dio a ApiException', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody(
        errorBody(
          status: 400,
          error: 'Bad Request',
          message: 'Revisa los datos',
          path: '/api/v1/asistente/datos/preguntas',
        ),
        400,
      ),
    );

    await expectLater(
      repository.preguntar('hola'),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 400)
            .having((e) => e.message, 'message', 'Revisa los datos'),
      ),
    );
  });
}
