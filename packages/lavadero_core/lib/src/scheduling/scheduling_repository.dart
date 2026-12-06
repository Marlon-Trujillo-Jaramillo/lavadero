import 'package:dio/dio.dart';

import '../models/checklist_item.dart';
import '../models/gasto.dart';
import '../models/incidencia.dart';
import '../models/incidencia_categoria.dart';
import '../models/profesional.dart';
import '../models/reporte_comisiones.dart';
import '../models/reserva.dart';
import '../models/resumen_ventas.dart';
import '../models/sucursal.dart';
import '../network/api_exception.dart';

/// Cliente de agenda/reservas (`/api/v1/agenda/reservas`) y de sucursales (`/api/v1/sucursales`,
/// necesario para elegir dónde reservar / de qué sucursal es la agenda del empleado).
class SchedulingRepository {
  SchedulingRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<List<Sucursal>> listarSucursales() async {
    try {
      final response = await _dio.get<List<dynamic>>('/sucursales');
      return (response.data ?? [])
          .map((json) => Sucursal.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Alta de una sucursal adicional (`ADMIN_TENANT`) — antes de esto, la única forma de tener más
  /// de una sucursal era una inserción manual en la base de datos.
  Future<Sucursal> crearSucursal({
    required String nombre,
    String? direccion,
    required int capacidadSimultanea,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/sucursales',
        data: {
          'nombre': nombre,
          'direccion': direccion,
          'capacidadSimultanea': capacidadSimultanea,
        },
      );
      return Sucursal.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<Sucursal> actualizarSucursal({
    required String id,
    required String nombre,
    String? direccion,
    required int capacidadSimultanea,
  }) async {
    try {
      final response = await _dio.put<Map<String, dynamic>>(
        '/sucursales/$id',
        data: {
          'nombre': nombre,
          'direccion': direccion,
          'capacidadSimultanea': capacidadSimultanea,
        },
      );
      return Sucursal.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Cliente: reserva un servicio en una sucursal para un horario.
  Future<Reserva> crear({
    required String sucursalId,
    required String servicioId,
    required DateTime fechaHoraInicio,
    String? vehiculoId,
    String? codigoCupon,
    String? empleadoId,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/agenda/reservas',
        data: {
          'sucursalId': sucursalId,
          'servicioId': servicioId,
          'fechaHoraInicio': fechaHoraInicio.toUtc().toIso8601String(),
          if (vehiculoId != null) 'vehiculoId': vehiculoId,
          if (codigoCupon != null && codigoCupon.trim().isNotEmpty)
            'codigoCupon': codigoCupon.trim(),
          if (empleadoId != null) 'empleadoId': empleadoId,
        },
      );
      return Reserva.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<List<Profesional>> listarProfesionales(String sucursalId) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/agenda/profesionales',
        queryParameters: {'sucursalId': sucursalId},
      );
      return (response.data ?? [])
          .map((json) => Profesional.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<List<DateTime>> horariosLibres({
    required String sucursalId,
    required String servicioId,
    required DateTime fecha,
    String? empleadoId,
  }) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/agenda/horarios-libres',
        queryParameters: {
          'sucursalId': sucursalId,
          'servicioId': servicioId,
          'fecha': fecha.toIso8601String().substring(0, 10),
          if (empleadoId != null) 'empleadoId': empleadoId,
        },
      );
      return (response.data ?? [])
          .map((value) => DateTime.parse(value as String))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Cliente: sus propias reservas (cualquier estado), más recientes primero. El backend aplica un
  /// tope por defecto (50); [limite] (máx. 200) y [desde] (solo reservas desde ese día) son
  /// opcionales.
  Future<List<Reserva>> misReservas({int? limite, DateTime? desde}) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/agenda/reservas/mias',
        queryParameters: {
          if (limite != null) 'limite': limite,
          if (desde != null) 'desde': desde.toIso8601String().substring(0, 10),
        },
      );
      return (response.data ?? [])
          .map((json) => Reserva.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Empleado/admin: agenda de una sucursal para un día.
  Future<List<Reserva>> agendaDelDia({
    required String sucursalId,
    required DateTime fecha,
  }) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/agenda/reservas',
        queryParameters: {
          'sucursalId': sucursalId,
          // El backend espera un ISO date (yyyy-MM-dd), no fecha-hora completa.
          'fecha': fecha.toIso8601String().substring(0, 10),
        },
      );
      return (response.data ?? [])
          .map((json) => Reserva.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Admin: resumen de ventas (ingresos, reservas completadas, servicios más pedidos) en un rango.
  Future<ResumenVentas> resumenVentas({
    required DateTime desde,
    required DateTime hasta,
  }) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/agenda/reportes/resumen',
        queryParameters: {
          'desde': desde.toIso8601String().substring(0, 10),
          'hasta': hasta.toIso8601String().substring(0, 10),
        },
      );
      return ResumenVentas.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<ResumenComisiones> comisiones({
    required DateTime desde,
    required DateTime hasta,
    String? sucursalId,
  }) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/agenda/reportes/comisiones',
        queryParameters: {
          'desde': desde.toIso8601String().substring(0, 10),
          'hasta': hasta.toIso8601String().substring(0, 10),
          if (sucursalId != null) 'sucursalId': sucursalId,
        },
      );
      return ResumenComisiones.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Ingresos, gastos y utilidad del periodo (`/finanzas/resumen`).
  Future<ResumenFinanciero> resumenFinanciero({
    required DateTime desde,
    required DateTime hasta,
  }) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/finanzas/resumen',
        queryParameters: {
          'desde': desde.toIso8601String().substring(0, 10),
          'hasta': hasta.toIso8601String().substring(0, 10),
        },
      );
      return ResumenFinanciero.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Gastos del periodo, el más reciente primero.
  Future<List<Gasto>> listarGastos({
    required DateTime desde,
    required DateTime hasta,
  }) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/gastos',
        queryParameters: {
          'desde': desde.toIso8601String().substring(0, 10),
          'hasta': hasta.toIso8601String().substring(0, 10),
        },
      );
      return (response.data ?? [])
          .map((json) => Gasto.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Registra un gasto operativo (opcionalmente imputado a una sucursal).
  Future<Gasto> registrarGasto({
    required DateTime fecha,
    required CategoriaGasto categoria,
    required String descripcion,
    required double monto,
    String? sucursalId,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/gastos',
        data: {
          'sucursalId': sucursalId,
          'fecha': fecha.toIso8601String().substring(0, 10),
          'categoria': categoria.wireValue,
          'descripcion': descripcion,
          'monto': monto,
        },
      );
      return Gasto.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<Reserva> asignarEmpleado(String reservaId, String? empleadoId) async {
    try {
      final response = await _dio.patch<Map<String, dynamic>>(
        '/agenda/reservas/$reservaId/empleado',
        data: {'empleadoId': empleadoId},
      );
      return Reserva.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<Reserva> iniciar(String reservaId) =>
      _cambiarEstado(reservaId, 'iniciar');

  Future<Reserva> completar(String reservaId) =>
      _cambiarEstado(reservaId, 'completar');

  Future<Reserva> cancelar(String reservaId) =>
      _cambiarEstado(reservaId, 'cancelar');

  Future<Reserva> _cambiarEstado(String reservaId, String accion) async {
    try {
      final response = await _dio.patch<Map<String, dynamic>>(
        '/agenda/reservas/$reservaId/$accion',
      );
      return Reserva.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Checklist de servicio de una reserva (los 5 ítems fijos, con su estado actual).
  Future<List<ChecklistItem>> obtenerChecklist(String reservaId) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/agenda/reservas/$reservaId/checklist',
      );
      return (response.data ?? [])
          .map((json) => ChecklistItem.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Marca/desmarca un ítem del checklist; devuelve la lista completa actualizada.
  Future<List<ChecklistItem>> marcarChecklistItem({
    required String reservaId,
    required String tipo,
    required bool completado,
  }) async {
    try {
      final response = await _dio.patch<List<dynamic>>(
        '/agenda/reservas/$reservaId/checklist/$tipo',
        data: {'completado': completado},
      );
      return (response.data ?? [])
          .map((json) => ChecklistItem.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Reporta un problema durante/después de un servicio (opcionalmente atado a una reserva).
  Future<Incidencia> crearIncidencia({
    required String sucursalId,
    String? reservaId,
    required IncidenciaCategoria categoria,
    required String descripcion,
  }) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/incidencias',
        data: {
          'sucursalId': sucursalId,
          'reservaId': reservaId,
          'categoria': categoria.wireValue,
          'descripcion': descripcion,
        },
      );
      return Incidencia.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Incidencias reportadas por el usuario actual.
  Future<List<Incidencia>> misIncidencias() async {
    try {
      final response = await _dio.get<List<dynamic>>('/incidencias/mias');
      return (response.data ?? [])
          .map((json) => Incidencia.fromJson(json as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
