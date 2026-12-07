import 'package:dio/dio.dart';

import '../network/api_exception.dart';

/// Respuesta a una pregunta del dueño sobre sus números (spec 030).
class RespuestaDatos {
  const RespuestaDatos({
    required this.tipo,
    this.titulo,
    this.columnas = const [],
    this.tipos = const [],
    this.filas = const [],
    this.sql,
    this.truncado = false,
    this.mensaje,
  });

  factory RespuestaDatos.fromJson(Map<String, dynamic> json) {
    return RespuestaDatos(
      tipo: json['tipo'] as String,
      titulo: json['titulo'] as String?,
      columnas: (json['columnas'] as List<dynamic>? ?? const [])
          .map((e) => e as String)
          .toList(),
      tipos: (json['tipos'] as List<dynamic>? ?? const [])
          .map((e) => e as String)
          .toList(),
      filas: (json['filas'] as List<dynamic>? ?? const [])
          .map((fila) => List<Object?>.from(fila as List<dynamic>))
          .toList(),
      sql: json['sql'] as String?,
      truncado: json['truncado'] as bool? ?? false,
      mensaje: json['mensaje'] as String?,
    );
  }

  /// `resultado`, `sin_respuesta`, `no_pude` o `no_disponible`.
  final String tipo;
  final String? titulo;
  final List<String> columnas;

  /// Uno por columna: `decimal`, `entero` o `texto`. En la web un `80000.00` del JSON llega como
  /// `int`, así que el tipo de la base es lo único que dice si una columna puede ser dinero.
  final List<String> tipos;

  /// Cada valor es número, texto, bool o `null`.
  final List<List<Object?>> filas;
  final String? sql;
  final bool truncado;
  final String? mensaje;

  bool get esResultado => tipo == 'resultado';
}

/// Preguntas en lenguaje natural sobre los datos del negocio
/// (`/api/v1/asistente/datos/preguntas`).
class DatosRepository {
  DatosRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<RespuestaDatos> preguntar(String pregunta) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/asistente/datos/preguntas',
        data: {'pregunta': pregunta.trim()},
      );
      return RespuestaDatos.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
