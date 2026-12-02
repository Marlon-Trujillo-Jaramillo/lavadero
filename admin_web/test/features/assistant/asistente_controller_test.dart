import 'package:admin_web/app/di/providers.dart';
import 'package:admin_web/features/assistant/application/asistente_controller.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

class MockCrmRepository extends Mock implements CrmRepository {}

class MockAsistenteRepository extends Mock implements AsistenteRepository {}

ClienteCrm _cliente(String id) => ClienteCrm(
  id: id,
  nombre: 'Cliente $id',
  email: '$id@example.com',
  visitas: 1,
  gastoTotal: 15000,
  moneda: 'COP',
  vehiculosActivos: 0,
  segmento: SegmentoCliente.nuevo,
);

void main() {
  late MockCrmRepository crm;
  late MockAsistenteRepository asistente;
  late ProviderContainer container;

  AsistenteController controller() =>
      container.read(asistenteControllerProvider.notifier);
  AsistenteState estado() => container.read(asistenteControllerProvider);

  setUp(() async {
    crm = MockCrmRepository();
    asistente = MockAsistenteRepository();
    when(
      () => crm.clientes(
        segmento: any(named: 'segmento'),
        busqueda: any(named: 'busqueda'),
        orden: any(named: 'orden'),
        pagina: any(named: 'pagina'),
        tamano: any(named: 'tamano'),
      ),
    ).thenAnswer(
      (_) async => PaginaClientes(
        clientes: [_cliente('a'), _cliente('b')],
        total: 2,
        pagina: 0,
        tamano: 25,
        porSegmento: const {SegmentoCliente.nuevo: 2},
      ),
    );
    container = ProviderContainer(
      overrides: [
        crmRepositoryProvider.overrideWithValue(crm),
        asistenteRepositoryProvider.overrideWithValue(asistente),
      ],
    );
    addTearDown(container.dispose);
    container.read(asistenteControllerProvider);
    await Future<void>.delayed(Duration.zero);
  });

  setUpAll(() => registerFallbackValue(OrdenClientes.ultimaVisita));

  test('elige el primer cliente del CRM al cargar', () {
    expect(estado().clienteId, 'a');
    expect(estado().cliente?.nombre, 'Cliente a');
  });

  test('enviar manda el historial previo y agrega la respuesta', () async {
    when(
      () => asistente.simular(
        clienteId: any(named: 'clienteId'),
        historial: any(named: 'historial'),
        mensaje: any(named: 'mensaje'),
      ),
    ).thenAnswer(
      (_) async =>
          const RespuestaAsistente(texto: 'Hola 👋', conIa: false, firma: 'f1'),
    );

    await controller().enviar('hola');
    await controller().enviar('precios');

    final llamadas = verify(
      () => asistente.simular(
        clienteId: 'a',
        historial: captureAny(named: 'historial'),
        mensaje: any(named: 'mensaje'),
      ),
    ).captured;
    expect((llamadas.first as List).length, 0);
    expect((llamadas.last as List).length, 2);
    // La respuesta vuelve con su firma: sin ella el servidor la descarta.
    expect(((llamadas.last as List)[1] as MensajeAsistente).firma, 'f1');
    expect(estado().mensajes.map((m) => m.texto), [
      'hola',
      'Hola 👋',
      'precios',
      'Hola 👋',
    ]);
    expect(estado().ultimaConIa, isFalse);
  });

  test('cambiar de cliente empieza una conversación nueva', () async {
    when(
      () => asistente.simular(
        clienteId: any(named: 'clienteId'),
        historial: any(named: 'historial'),
        mensaje: any(named: 'mensaje'),
      ),
    ).thenAnswer(
      (_) async => const RespuestaAsistente(texto: 'ok', conIa: true),
    );
    await controller().enviar('hola');

    controller().elegirCliente('b');

    expect(estado().clienteId, 'b');
    expect(estado().mensajes, isEmpty);
    expect(estado().ultimaConIa, isNull);
  });

  test(
    'un error del servidor queda en el estado y no bloquea el chat',
    () async {
      when(
        () => asistente.simular(
          clienteId: any(named: 'clienteId'),
          historial: any(named: 'historial'),
          mensaje: any(named: 'mensaje'),
        ),
      ).thenThrow(
        const ApiException(statusCode: 404, message: 'Cliente no encontrado'),
      );

      await controller().enviar('hola');

      expect(estado().errorMessage, 'Cliente no encontrado');
      expect(estado().enviando, isFalse);
    },
  );
}
