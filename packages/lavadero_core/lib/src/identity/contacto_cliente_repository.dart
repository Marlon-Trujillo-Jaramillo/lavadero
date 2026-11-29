import 'package:dio/dio.dart';

import '../models/contacto_cliente.dart';
import '../network/api_exception.dart';

/// Celular y consentimiento de WhatsApp del cliente autenticado
/// (`/api/v1/clientes/me/contacto`, spec 015 fase 2).
class ContactoClienteRepository {
  ContactoClienteRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<ContactoCliente> obtener() async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/clientes/me/contacto',
      );
      return ContactoCliente.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Guarda el celular y el consentimiento. Un [telefono] vacío lo borra; aceptar sin celular
  /// válido lo rechaza el backend (400). Al retirar el consentimiento el backend limpia la fecha.
  Future<ContactoCliente> guardar({
    String? telefono,
    required bool aceptaWhatsapp,
  }) async {
    try {
      final limpio = telefono?.trim();
      final response = await _dio.put<Map<String, dynamic>>(
        '/clientes/me/contacto',
        data: {
          'telefono': limpio == null || limpio.isEmpty ? null : limpio,
          'aceptaWhatsapp': aceptaWhatsapp,
        },
      );
      return ContactoCliente.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
