import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mocktail/mocktail.dart';

import '../support/mock_http_client_adapter.dart';

void main() {
  group('ContactoCliente.fromJson', () {
    test('lee celular, consentimiento y fecha', () {
      final contacto = ContactoCliente.fromJson({
        'telefono': '3001234567',
        'aceptaWhatsapp': true,
        'aceptaWhatsappEn': '2026-11-29T15:00:00Z',
      });
      expect(contacto.telefono, '3001234567');
      expect(contacto.aceptaWhatsapp, isTrue);
      expect(contacto.aceptaWhatsappEn, DateTime.utc(2026, 11, 29, 15));
    });

    test('un cliente sin datos viene sin celular ni consentimiento', () {
      final contacto = ContactoCliente.fromJson({
        'telefono': null,
        'aceptaWhatsapp': false,
        'aceptaWhatsappEn': null,
      });
      expect(contacto.telefono, isNull);
      expect(contacto.aceptaWhatsapp, isFalse);
      expect(contacto.aceptaWhatsappEn, isNull);
    });
  });

  group('ContactoCliente.validarTelefono', () {
    test('acepta celular colombiano con separadores', () {
      expect(ContactoCliente.validarTelefono('3001234567'), isNull);
      expect(ContactoCliente.validarTelefono('300 123-4567'), isNull);
      expect(ContactoCliente.validarTelefono('(300) 123 4567'), isNull);
    });

    test('acepta internacional con +', () {
      expect(ContactoCliente.validarTelefono('+57 300 123 4567'), isNull);
      expect(ContactoCliente.validarTelefono('+34612345678'), isNull);
    });

    test('rechaza lo que el backend rechaza', () {
      for (final invalido in [
        'abc',
        '300123456',
        '30012345678',
        '2001234567',
        '573001234567',
        '+3001234567',
      ]) {
        expect(
          ContactoCliente.validarTelefono(invalido),
          isNotNull,
          reason: invalido,
        );
      }
    });

    test('vacío es válido salvo que sea obligatorio', () {
      expect(ContactoCliente.validarTelefono(''), isNull);
      expect(ContactoCliente.validarTelefono(null), isNull);
      expect(
        ContactoCliente.validarTelefono('  ', obligatorio: true),
        isNotNull,
      );
    });
  });

  group('ContactoClienteRepository', () {
    late MockHttpClientAdapter adapter;
    late ContactoClienteRepository repository;

    setUpAll(() => registerFallbackValue(FakeRequestOptions()));

    setUp(() {
      adapter = MockHttpClientAdapter();
      final dio = Dio(
        BaseOptions(baseUrl: 'https://api.test.lavadero.app/api/v1'),
      )..httpClientAdapter = adapter;
      repository = ContactoClienteRepository(dio: dio);
    });

    RequestOptions ultimaPeticion() =>
        verify(() => adapter.fetch(captureAny(), any(), any())).captured.last
            as RequestOptions;

    test('obtener lee el contacto actual', () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody({
          'telefono': '3001234567',
          'aceptaWhatsapp': true,
          'aceptaWhatsappEn': '2026-11-29T15:00:00Z',
        }, 200),
      );

      final contacto = await repository.obtener();

      expect(contacto.telefono, '3001234567');
      expect(contacto.aceptaWhatsapp, isTrue);
      final peticion = ultimaPeticion();
      expect(peticion.method, 'GET');
      expect(peticion.path, '/clientes/me/contacto');
    });

    test(
      'guardar hace PUT con el celular recortado y el consentimiento',
      () async {
        when(() => adapter.fetch(any(), any(), any())).thenAnswer(
          (_) async => jsonResponseBody({
            'telefono': '3001234567',
            'aceptaWhatsapp': true,
            'aceptaWhatsappEn': '2026-11-29T15:00:00Z',
          }, 200),
        );

        await repository.guardar(
          telefono: ' 300 123 4567 ',
          aceptaWhatsapp: true,
        );

        final peticion = ultimaPeticion();
        expect(peticion.method, 'PUT');
        expect(peticion.path, '/clientes/me/contacto');
        expect(peticion.data, {
          'telefono': '300 123 4567',
          'aceptaWhatsapp': true,
        });
      },
    );

    test('guardar con celular vacío envía null', () async {
      when(() => adapter.fetch(any(), any(), any())).thenAnswer(
        (_) async => jsonResponseBody({
          'telefono': null,
          'aceptaWhatsapp': false,
          'aceptaWhatsappEn': null,
        }, 200),
      );

      await repository.guardar(telefono: '  ', aceptaWhatsapp: false);

      expect(ultimaPeticion().data, {
        'telefono': null,
        'aceptaWhatsapp': false,
      });
    });

    test(
      'un celular inválido llega como ApiException con el mensaje',
      () async {
        when(() => adapter.fetch(any(), any(), any())).thenAnswer(
          (_) async => jsonResponseBody(
            errorBody(
              status: 400,
              error: 'Bad Request',
              message: 'El celular debe tener 10 dígitos',
              path: '/api/v1/clientes/me/contacto',
            ),
            400,
          ),
        );

        await expectLater(
          repository.guardar(telefono: '123', aceptaWhatsapp: true),
          throwsA(
            isA<ApiException>().having(
              (e) => e.message,
              'message',
              contains('10 dígitos'),
            ),
          ),
        );
      },
    );
  });

  test('Reserva.fromJson lee nombre y celular del cliente de la agenda', () {
    final reserva = Reserva.fromJson({
      'id': 'r-1',
      'sucursalId': 's-1',
      'servicioId': 'sv-1',
      'clienteId': 'c-1',
      'fechaHoraInicio': '2026-12-01T15:00:00Z',
      'fechaHoraFin': '2026-12-01T15:30:00Z',
      'duracionEstimadaMinutos': 30,
      'precio': 25000,
      'moneda': 'COP',
      'estado': 'PENDIENTE',
      'clienteNombre': 'Ana Pérez',
      'clienteTelefono': '3001234567',
    });
    expect(reserva.clienteNombre, 'Ana Pérez');
    expect(reserva.clienteTelefono, '3001234567');
  });

  test(
    'Reserva.fromJson tolera la agenda sin celular (sin consentimiento)',
    () {
      final reserva = Reserva.fromJson({
        'id': 'r-1',
        'sucursalId': 's-1',
        'servicioId': 'sv-1',
        'clienteId': 'c-1',
        'fechaHoraInicio': '2026-12-01T15:00:00Z',
        'fechaHoraFin': '2026-12-01T15:30:00Z',
        'duracionEstimadaMinutos': 30,
        'precio': 25000,
        'moneda': 'COP',
        'estado': 'PENDIENTE',
        'clienteNombre': 'Ana Pérez',
        'clienteTelefono': null,
      });
      expect(reserva.clienteNombre, 'Ana Pérez');
      expect(reserva.clienteTelefono, isNull);
    },
  );
}
