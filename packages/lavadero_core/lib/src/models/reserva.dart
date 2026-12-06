import 'reserva_estado.dart';

/// Una reserva (`/api/v1/agenda/reservas`). Precio/duración vienen ya congelados desde el backend
/// al momento de la reserva — ver `docs/specs/002-agenda-reservas.md`.
class Reserva {
  const Reserva({
    required this.id,
    required this.sucursalId,
    required this.servicioId,
    required this.clienteId,
    required this.fechaHoraInicio,
    required this.fechaHoraFin,
    required this.duracionEstimadaMinutos,
    required this.precio,
    required this.moneda,
    required this.estado,
    this.vehiculoId,
    this.vehiculoPlaca,
    this.promocionId,
    this.precioLista,
    this.clienteNombre,
    this.clienteTelefono,
    this.empleadoId,
    this.empleadoNombre,
  });

  factory Reserva.fromJson(Map<String, dynamic> json) => Reserva(
    id: json['id'] as String,
    sucursalId: json['sucursalId'] as String,
    servicioId: json['servicioId'] as String,
    clienteId: json['clienteId'] as String,
    fechaHoraInicio: DateTime.parse(json['fechaHoraInicio'] as String),
    fechaHoraFin: DateTime.parse(json['fechaHoraFin'] as String),
    duracionEstimadaMinutos: json['duracionEstimadaMinutos'] as int,
    precio: (json['precio'] as num).toDouble(),
    moneda: json['moneda'] as String,
    estado: ReservaEstado.fromWireValue(json['estado'] as String),
    vehiculoId: json['vehiculoId'] as String?,
    vehiculoPlaca: json['vehiculoPlaca'] as String?,
    promocionId: json['promocionId'] as String?,
    precioLista: (json['precioLista'] as num?)?.toDouble(),
    clienteNombre: json['clienteNombre'] as String?,
    clienteTelefono: json['clienteTelefono'] as String?,
    empleadoId: json['empleadoId'] as String?,
    empleadoNombre: json['empleadoNombre'] as String?,
  );

  final String id;
  final String sucursalId;
  final String servicioId;
  final String clienteId;
  final DateTime fechaHoraInicio;
  final DateTime fechaHoraFin;
  final int duracionEstimadaMinutos;
  final double precio;
  final String moneda;
  final ReservaEstado estado;

  /// Vehículo elegido al reservar (opcional) y su placa congelada en ese momento.
  final String? vehiculoId;
  final String? vehiculoPlaca;

  /// Promoción aplicada al reservar (opcional). [precio] ya es el precio
  /// final; [precioLista] es el de antes del descuento.
  final String? promocionId;
  final double? precioLista;

  /// Contacto del cliente para los avisos por WhatsApp (spec 015). Solo la agenda del staff los
  /// trae, y [clienteTelefono] únicamente si el cliente aceptó recibir avisos; si no, es `null`.
  final String? clienteNombre;
  final String? clienteTelefono;

  final String? empleadoId;
  final String? empleadoNombre;

  Map<String, dynamic> toJson() => {
    'id': id,
    'sucursalId': sucursalId,
    'servicioId': servicioId,
    'clienteId': clienteId,
    'fechaHoraInicio': fechaHoraInicio.toIso8601String(),
    'fechaHoraFin': fechaHoraFin.toIso8601String(),
    'duracionEstimadaMinutos': duracionEstimadaMinutos,
    'precio': precio,
    'moneda': moneda,
    'estado': estado.wireValue,
    'vehiculoId': vehiculoId,
    'vehiculoPlaca': vehiculoPlaca,
    'promocionId': promocionId,
    'precioLista': precioLista,
    'clienteNombre': clienteNombre,
    'clienteTelefono': clienteTelefono,
    'empleadoId': empleadoId,
    'empleadoNombre': empleadoNombre,
  };

  /// Lo que se ahorró el cliente, o 0 si no hubo promoción.
  double get descuento => precioLista == null ? 0 : precioLista! - precio;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is Reserva &&
          other.id == id &&
          other.sucursalId == sucursalId &&
          other.servicioId == servicioId &&
          other.clienteId == clienteId &&
          other.fechaHoraInicio == fechaHoraInicio &&
          other.fechaHoraFin == fechaHoraFin &&
          other.duracionEstimadaMinutos == duracionEstimadaMinutos &&
          other.precio == precio &&
          other.moneda == moneda &&
          other.estado == estado &&
          other.vehiculoId == vehiculoId &&
          other.vehiculoPlaca == vehiculoPlaca &&
          other.promocionId == promocionId &&
          other.precioLista == precioLista &&
          other.clienteNombre == clienteNombre &&
          other.clienteTelefono == clienteTelefono &&
          other.empleadoId == empleadoId &&
          other.empleadoNombre == empleadoNombre;

  @override
  int get hashCode => Object.hash(
    id,
    sucursalId,
    servicioId,
    clienteId,
    fechaHoraInicio,
    fechaHoraFin,
    duracionEstimadaMinutos,
    precio,
    moneda,
    estado,
    vehiculoId,
    vehiculoPlaca,
    promocionId,
    precioLista,
    clienteNombre,
    clienteTelefono,
    empleadoId,
    empleadoNombre,
  );

  @override
  String toString() =>
      'Reserva(id: $id, fechaHoraInicio: $fechaHoraInicio, estado: $estado)';
}
