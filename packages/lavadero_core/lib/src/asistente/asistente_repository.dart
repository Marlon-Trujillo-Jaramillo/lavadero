import 'package:dio/dio.dart';

import '../network/api_exception.dart';

/// Quién escribió un mensaje del chat con el asistente.
enum AutorMensaje {
  cliente('cliente'),
  asistente('asistente');

  const AutorMensaje(this.wireValue);

  final String wireValue;
}

/// Un mensaje del chat tal como lo ve el cliente.
class MensajeAsistente {
  const MensajeAsistente({required this.autor, required this.texto});

  final AutorMensaje autor;
  final String texto;

  bool get esDelCliente => autor == AutorMensaje.cliente;

  Map<String, dynamic> toJson() => {'autor': autor.wireValue, 'texto': texto};
}

/// Respuesta del asistente. [conIa] es falso cuando respondió el motor de
/// reglas (sin llave de IA, cuota agotada o fallo del modelo).
class RespuestaAsistente {
  const RespuestaAsistente({required this.texto, required this.conIa});

  factory RespuestaAsistente.fromJson(Map<String, dynamic> json) =>
      RespuestaAsistente(
        texto: json['texto'] as String,
        conIa: json['motor'] == 'ia',
      );

  final String texto;
  final bool conIa;
}

/// Asistente conversacional (`/api/v1/asistente`). El servidor no guarda la
/// conversación: cada mensaje viaja con el [historial] previo.
class AsistenteRepository {
  AsistenteRepository({required Dio dio}) : _dio = dio;

  /// El servidor acepta hasta 20 mensajes previos; se mandan los últimos.
  static const historialMaximo = 20;

  final Dio _dio;

  /// Simulador del panel: el dueño escribe como si fuera [clienteId].
  Future<RespuestaAsistente> simular({
    required String clienteId,
    required List<MensajeAsistente> historial,
    required String mensaje,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/asistente/simulador',
        data: {
          'clienteId': clienteId,
          'historial': _recortar(historial).map((m) => m.toJson()).toList(),
          'mensaje': mensaje.trim(),
        },
      );
      return RespuestaAsistente.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// El cliente (app móvil) le escribe al asistente a su propio nombre.
  Future<RespuestaAsistente> enviar({
    required List<MensajeAsistente> historial,
    required String mensaje,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/asistente/mensajes',
        data: {
          'historial': _recortar(historial).map((m) => m.toJson()).toList(),
          'mensaje': mensaje.trim(),
        },
      );
      return RespuestaAsistente.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  static List<MensajeAsistente> _recortar(List<MensajeAsistente> historial) =>
      historial.length <= historialMaximo
      ? historial
      : historial.sublist(historial.length - historialMaximo);
}
