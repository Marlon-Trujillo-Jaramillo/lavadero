import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

void main() {
  late MockHttpClientAdapter adapter;
  late ConocimientoRepository repository;

  setUpAll(() => registerFallbackValue(FakeRequestOptions()));

  setUp(() {
    adapter = MockHttpClientAdapter();
    final dio = Dio(
      BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
    )..httpClientAdapter = adapter;
    repository = ConocimientoRepository(dio: dio);
  });

  RequestOptions ultimaPeticion() =>
      verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
          as RequestOptions;

  Map<String, dynamic> documento(String id, String categoria) => {
    'id': id,
    'titulo': 'Política de parqueadero',
    'categoria': categoria,
    'contenido': 'El parqueadero está sujeto a disponibilidad.',
    'activo': true,
    'fragmentos': 3,
    'fragmentosSinVector': 2,
    'actualizadoEn': '2026-12-07T15:30:00Z',
  };

  test('listar lee los documentos y las cuatro categorías', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody([
        documento('d-1', 'POLITICA'),
        documento('d-2', 'PREGUNTA_FRECUENTE'),
        documento('d-3', 'CUIDADOS'),
        documento('d-4', 'OTRO'),
      ], 200),
    );

    final documentos = await repository.listar();

    final peticion = ultimaPeticion();
    expect(peticion.method, 'GET');
    expect(peticion.path, '/conocimiento/documentos');
    expect(documentos.map((d) => d.categoria), [
      CategoriaConocimiento.politica,
      CategoriaConocimiento.preguntaFrecuente,
      CategoriaConocimiento.cuidados,
      CategoriaConocimiento.otro,
    ]);
    final primero = documentos.first;
    expect(primero.id, 'd-1');
    expect(primero.titulo, 'Política de parqueadero');
    expect(primero.contenido, 'El parqueadero está sujeto a disponibilidad.');
    expect(primero.activo, isTrue);
    expect(primero.fragmentos, 3);
    expect(primero.fragmentosSinVector, 2);
    expect(primero.actualizadoEn, DateTime.parse('2026-12-07T15:30:00Z'));
  });

  test('crear envía el documento recortado y devuelve su id', () async {
    when(
      () => adapter.fetch(any(), any(), any()),
    ).thenAnswer((_) async => jsonResponseBody({'id': 'd-nuevo'}, 201));

    final id = await repository.crear(
      titulo: '  Cuidados después del pulido  ',
      categoria: CategoriaConocimiento.cuidados,
      contenido: '  No lavar durante las primeras 24 horas.  ',
      activo: false,
    );

    final peticion = ultimaPeticion();
    expect(peticion.method, 'POST');
    expect(peticion.path, '/conocimiento/documentos');
    expect(peticion.data, {
      'titulo': 'Cuidados después del pulido',
      'categoria': 'CUIDADOS',
      'contenido': 'No lavar durante las primeras 24 horas.',
      'activo': false,
    });
    expect(id, 'd-nuevo');
  });

  test('actualizar envía todos los campos al documento indicado', () async {
    when(
      () => adapter.fetch(any(), any(), any()),
    ).thenAnswer((_) async => ResponseBody.fromString('', 204));

    await repository.actualizar(
      id: 'd-7',
      titulo: '  Información general  ',
      categoria: CategoriaConocimiento.otro,
      contenido: '  Abrimos de lunes a sábado.  ',
      activo: true,
    );

    final peticion = ultimaPeticion();
    expect(peticion.method, 'PUT');
    expect(peticion.path, '/conocimiento/documentos/d-7');
    expect(peticion.data, {
      'titulo': 'Información general',
      'categoria': 'OTRO',
      'contenido': 'Abrimos de lunes a sábado.',
      'activo': true,
    });
  });

  test('eliminar usa el documento indicado', () async {
    when(
      () => adapter.fetch(any(), any(), any()),
    ).thenAnswer((_) async => ResponseBody.fromString('', 204));

    await repository.eliminar('d-7');

    final peticion = ultimaPeticion();
    expect(peticion.method, 'DELETE');
    expect(peticion.path, '/conocimiento/documentos/d-7');
  });

  test('probar envía la pregunta y lee puntajes y orígenes', () async {
    when(() => adapter.fetch(any(), any(), any())).thenAnswer(
      (_) async => jsonResponseBody([
        {
          'documentoId': 'd-1',
          'titulo': 'Parqueadero',
          'texto': 'Hay parqueadero para clientes.',
          'puntaje': 0.03125,
          'encontradoPor': 'TEXTO',
        },
        {
          'documentoId': 'd-2',
          'titulo': 'Cuidados',
          'texto': 'Evita el sol directo después del encerado.',
          'puntaje': 1,
          'encontradoPor': 'VECTOR',
        },
        {
          'documentoId': 'd-3',
          'titulo': 'Horarios',
          'texto': 'Los sábados cerramos a las 6 p. m.',
          'puntaje': 0.016,
          'encontradoPor': 'AMBAS',
        },
      ], 200),
    );

    final fragmentos = await repository.probar('  ¿Dónde parqueo?  ');

    final peticion = ultimaPeticion();
    expect(peticion.method, 'POST');
    expect(peticion.path, '/conocimiento/probar');
    expect(peticion.data, {'pregunta': '¿Dónde parqueo?'});
    expect(fragmentos.map((f) => f.encontradoPor), [
      OrigenFragmento.texto,
      OrigenFragmento.vector,
      OrigenFragmento.ambas,
    ]);
    expect(fragmentos.first.documentoId, 'd-1');
    expect(fragmentos.first.titulo, 'Parqueadero');
    expect(fragmentos.first.texto, 'Hay parqueadero para clientes.');
    expect(fragmentos.first.puntaje, 0.03125);
    expect(fragmentos[1].puntaje, 1.0);
  });

  final llamadas = <String, Future<void> Function(ConocimientoRepository)>{
    'listar': (repo) async => await repo.listar(),
    'crear': (repo) async => await repo.crear(
      titulo: 'Título',
      categoria: CategoriaConocimiento.politica,
      contenido: 'Contenido',
      activo: true,
    ),
    'actualizar': (repo) async => await repo.actualizar(
      id: 'd-1',
      titulo: 'Título',
      categoria: CategoriaConocimiento.politica,
      contenido: 'Contenido',
      activo: true,
    ),
    'eliminar': (repo) async => await repo.eliminar('d-1'),
    'probar': (repo) async => await repo.probar('Pregunta'),
  };

  for (final llamada in llamadas.entries) {
    test('${llamada.key} traduce el error de Dio a ApiException', () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody(
          errorBody(
            status: 400,
            error: 'Bad Request',
            message: 'Revisa los datos',
            path: '/api/v1/conocimiento/documentos',
          ),
          400,
        ),
      );

      await expectLater(
        llamada.value(repository),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', 400)
              .having((e) => e.message, 'message', 'Revisa los datos'),
        ),
      );
    });
  }
}
