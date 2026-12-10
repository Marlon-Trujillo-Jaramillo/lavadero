import 'package:dio/dio.dart';

import '../network/api_exception.dart';

/// Respuesta a una pregunta del dueño sobre su negocio (spec 031).
class RespuestaNegocio {
  const RespuestaNegocio({
    required this.texto,
    this.areas = const [],
    required this.motor,
    this.fueraDeAlcance = false,
  });

  factory RespuestaNegocio.fromJson(Map<String, dynamic> json) {
    return RespuestaNegocio(
      texto: json['texto'] as String,
      areas: (json['areas'] as List<dynamic>? ?? const [])
          .map((e) => e as String)
          .toList(),
      motor: json['motor'] as String,
      fueraDeAlcance: json['fueraDeAlcance'] as bool? ?? false,
    );
  }

  final String texto;
  final List<String> areas;
  final String motor;
  final bool fueraDeAlcance;
}

/// Preguntas en lenguaje natural sobre el negocio (`/api/v1/asistente/negocio`).
class NegocioRepository {
  NegocioRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<RespuestaNegocio> preguntar(String pregunta) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/asistente/negocio',
        data: {'pregunta': pregunta.trim()},
      );
      return RespuestaNegocio.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
