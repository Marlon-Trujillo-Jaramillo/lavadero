import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/features/reports/application/pregunta_datos_controller.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockDatosRepository extends Mock implements DatosRepository {}

void main() {
  late MockDatosRepository repo;
  late ProviderContainer container;

  setUp(() {
    repo = MockDatosRepository();
    container = ProviderContainer(
      overrides: [datosRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);
  });

  PreguntaDatosState leer() => container.read(preguntaDatosControllerProvider);

  test('no carga nada al construirse', () {
    expect(leer().respuesta, isNull);
    expect(leer().isLoading, isFalse);
    verifyZeroInteractions(repo);
  });

  test('preguntar guarda la respuesta', () async {
    const respuesta = RespuestaDatos(
      tipo: 'resultado',
      columnas: ['total'],
      filas: [
        [1000],
      ],
    );
    when(() => repo.preguntar('hola')).thenAnswer((_) async => respuesta);

    await container
        .read(preguntaDatosControllerProvider.notifier)
        .preguntar(' hola ');

    expect(leer().respuesta, same(respuesta));
    expect(leer().isLoading, isFalse);
    expect(leer().errorMessage, isNull);
  });

  test('un error queda en errorMessage', () async {
    when(
      () => repo.preguntar(any()),
    ).thenThrow(ApiException(message: 'Sin conexión'));

    await container
        .read(preguntaDatosControllerProvider.notifier)
        .preguntar('hola');

    expect(leer().errorMessage, 'Sin conexión');
    expect(leer().respuesta, isNull);
    expect(leer().isLoading, isFalse);
  });

  test('el texto vacío se ignora', () async {
    await container
        .read(preguntaDatosControllerProvider.notifier)
        .preguntar('   ');

    verifyZeroInteractions(repo);
    expect(leer().isLoading, isFalse);
  });
}
