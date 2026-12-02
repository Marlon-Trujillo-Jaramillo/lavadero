import 'package:dio/dio.dart';

import '../network/api_exception.dart';

/// Estado de una factura electrónica (ver docs/specs/018).
enum EstadoFactura {
  pendiente('PENDIENTE', 'Pendiente'),
  enProceso('EN_PROCESO', 'En proceso'),
  errorEnvio('ERROR_ENVIO', 'No se envió'),
  rechazada('RECHAZADA', 'Rechazada'),
  aceptada('ACEPTADA', 'Aceptada');

  const EstadoFactura(this.wireValue, this.label);

  final String wireValue;
  final String label;

  bool get reintentable => this != aceptada;

  static EstadoFactura fromWire(String value) => values.firstWhere(
    (e) => e.wireValue == value,
    orElse: () => EstadoFactura.pendiente,
  );
}

/// Tipo de documento del cliente que pide factura a su nombre.
enum TipoDocumentoCliente {
  cc('CC', 'Cédula de ciudadanía'),
  nit('NIT', 'NIT'),
  ce('CE', 'Cédula de extranjería'),
  pp('PP', 'Pasaporte');

  const TipoDocumentoCliente(this.wireValue, this.label);

  final String wireValue;
  final String label;
}

/// Cliente que pide la factura a su nombre (si no, va a consumidor final).
class ClienteFactura {
  const ClienteFactura({
    required this.tipoDocumento,
    required this.documento,
    required this.nombre,
    this.correo,
  });

  final TipoDocumentoCliente tipoDocumento;
  final String documento;
  final String nombre;
  final String? correo;

  Map<String, dynamic> toJson() => {
    'tipoDocumento': tipoDocumento.wireValue,
    'documento': documento.trim(),
    'nombre': nombre.trim(),
    if (correo != null && correo!.trim().isNotEmpty) 'correo': correo!.trim(),
  };
}

/// Datos con que el lavadero factura: NIT, razón social y resolución.
class DatosFiscales {
  const DatosFiscales({
    required this.nit,
    required this.razonSocial,
    required this.resolucion,
    required this.prefijo,
    required this.rangoDesde,
    required this.rangoHasta,
    required this.siguienteNumero,
    required this.numerosDisponibles,
    required this.porcentajeIva,
  });

  factory DatosFiscales.fromJson(Map<String, dynamic> json) => DatosFiscales(
    nit: json['nit'] as String,
    razonSocial: json['razonSocial'] as String,
    resolucion: json['resolucion'] as String,
    prefijo: json['prefijo'] as String,
    rangoDesde: (json['rangoDesde'] as num).toInt(),
    rangoHasta: (json['rangoHasta'] as num).toInt(),
    siguienteNumero: (json['siguienteNumero'] as num).toInt(),
    numerosDisponibles: (json['numerosDisponibles'] as num).toInt(),
    porcentajeIva: (json['porcentajeIva'] as num).toDouble(),
  );

  final String nit;
  final String razonSocial;
  final String resolucion;
  final String prefijo;
  final int rangoDesde;
  final int rangoHasta;
  final int siguienteNumero;
  final int numerosDisponibles;
  final double porcentajeIva;
}

/// [datos] null = aún no configura la facturación. [simulado] = el proveedor
/// es el de la demo: no se envía nada a la DIAN.
class EstadoFacturacion {
  const EstadoFacturacion({required this.datos, required this.proveedor});

  factory EstadoFacturacion.fromJson(Map<String, dynamic> json) =>
      EstadoFacturacion(
        datos: json['datos'] == null
            ? null
            : DatosFiscales.fromJson(json['datos'] as Map<String, dynamic>),
        proveedor: json['proveedor'] as String,
      );

  final DatosFiscales? datos;
  final String proveedor;

  bool get simulado => proveedor == 'simulado';
}

class Factura {
  const Factura({
    required this.id,
    required this.reservaId,
    required this.numero,
    required this.estado,
    required this.total,
    required this.iva,
    required this.moneda,
    required this.creadaEn,
    this.cufe,
    this.pdfUrl,
    this.motivo,
    this.cliente,
  });

  factory Factura.fromJson(Map<String, dynamic> json) => Factura(
    id: json['id'] as String,
    reservaId: json['reservaId'] as String,
    numero: json['numero'] as String,
    estado: EstadoFactura.fromWire(json['estado'] as String),
    total: json['total'] as num,
    iva: json['iva'] as num,
    moneda: json['moneda'] as String,
    creadaEn: DateTime.parse(json['creadaEn'] as String).toLocal(),
    cufe: json['cufe'] as String?,
    pdfUrl: json['pdfUrl'] as String?,
    motivo: json['motivo'] as String?,
    cliente: json['cliente'] as String?,
  );

  final String id;
  final String reservaId;
  final String numero;
  final EstadoFactura estado;
  final num total;
  final num iva;
  final String moneda;
  final DateTime creadaEn;
  final String? cufe;
  final String? pdfUrl;
  final String? motivo;

  /// "Nombre · TIPO número" si va a nombre del cliente; null = consumidor final.
  final String? cliente;
}

/// Un servicio completado que aún no tiene factura.
class ReservaPorFacturar {
  const ReservaPorFacturar({
    required this.reservaId,
    required this.servicio,
    required this.fecha,
    required this.precio,
    required this.moneda,
    this.cliente,
  });

  factory ReservaPorFacturar.fromJson(Map<String, dynamic> json) =>
      ReservaPorFacturar(
        reservaId: json['reservaId'] as String,
        servicio: json['servicio'] as String,
        cliente: json['cliente'] as String?,
        fecha: DateTime.parse(json['fecha'] as String).toLocal(),
        precio: json['precio'] as num,
        moneda: json['moneda'] as String,
      );

  final String reservaId;
  final String servicio;
  final String? cliente;
  final DateTime fecha;
  final num precio;
  final String moneda;
}

/// Facturación electrónica (`/api/v1/facturacion`).
class FacturacionRepository {
  FacturacionRepository({required Dio dio}) : _dio = dio;

  final Dio _dio;

  Future<EstadoFacturacion> estado() async {
    try {
      final response = await _dio.get<Map<String, dynamic>>('/facturacion');
      return EstadoFacturacion.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<DatosFiscales> guardarDatos({
    required String nit,
    required String razonSocial,
    required String resolucion,
    required String prefijo,
    required int rangoDesde,
    required int rangoHasta,
    required double porcentajeIva,
  }) async {
    try {
      final response = await _dio.put<Map<String, dynamic>>(
        '/facturacion/datos-fiscales',
        data: {
          'nit': nit.trim(),
          'razonSocial': razonSocial.trim(),
          'resolucion': resolucion.trim(),
          'prefijo': prefijo.trim().toUpperCase(),
          'rangoDesde': rangoDesde,
          'rangoHasta': rangoHasta,
          'porcentajeIva': porcentajeIva,
        },
      );
      return DatosFiscales.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<List<ReservaPorFacturar>> porFacturar({int dias = 30}) async {
    try {
      final response = await _dio.get<List<dynamic>>(
        '/facturacion/por-facturar',
        queryParameters: {'dias': dias},
      );
      return response.data!
          .map((e) => ReservaPorFacturar.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<List<Factura>> facturas() async {
    try {
      final response = await _dio.get<List<dynamic>>('/facturacion/facturas');
      return response.data!
          .map((e) => Factura.fromJson(e as Map<String, dynamic>))
          .toList();
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// Factura el servicio (a [cliente] si la pide a su nombre; si no, a
  /// consumidor final), o lo reintenta con el mismo número si falló.
  Future<Factura> facturar(String reservaId, {ClienteFactura? cliente}) async {
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        '/facturacion/reservas/$reservaId',
        data: cliente?.toJson(),
      );
      return Factura.fromJson(response.data!);
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }
}
