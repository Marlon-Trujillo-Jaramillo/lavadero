import 'package:dio/dio.dart';

import '../network/api_exception.dart';
import 'conocimiento_models.dart';

/// Base de conocimiento del negocio (`/api/v1/conocimiento`).
class ConocimientoRepository {
  ConocimientoRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<List<DocumentoConocimiento>> listar() async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/conocimiento/documentos',
      );
      return response.data!
          .map((e) => DocumentoConocimiento.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<String> crear({
    required String titulo,
    required CategoriaConocimiento categoria,
    required String contenido,
    required bool activo,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/conocimiento/documentos',
        data: {
          'titulo': titulo.trim(),
          'categoria': categoria.wireValue,
          'contenido': contenido.trim(),
          'activo': activo,
        },
      );
      return response.data!['id'] as String;
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<void> actualizar({
    required String id,
    required String titulo,
    required CategoriaConocimiento categoria,
    required String contenido,
    required bool activo,
  }) async {
    try {
      await _dio.put<void>(
        '/conocimiento/documentos/$id',
        data: {
          'titulo': titulo.trim(),
          'categoria': categoria.wireValue,
          'contenido': contenido.trim(),
          'activo': activo,
        },
      );
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<void> eliminar(String id) async {
    try {
      await _dio.delete<void>('/conocimiento/documentos/$id');
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<List<FragmentoEncontrado>> probar(String pregunta) async {
    try {
      final response = await _dio.post<List<dynamic>>(
        '/conocimiento/probar',
        data: {'pregunta': pregunta.trim()},
      );
      return response.data!
          .map((e) => FragmentoEncontrado.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
