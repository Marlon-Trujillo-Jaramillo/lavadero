import '../format/formato.dart';
import '../models/reserva.dart';
import '../models/reserva_estado.dart';

/// Avisos por WhatsApp de la fase 1 (spec 015): enlaces `wa.me` con el mensaje ya escrito, sin API
/// ni costo. Lógica pura, sin I/O: el panel solo abre el [Uri] que devuelve [enlace].
abstract final class AvisosWhatsapp {
  static const _prefijoColombia = '57';
  static const _desfaseBogota = Duration(hours: 5);

  /// Normaliza un teléfono a dígitos con indicativo de país (formato que pide `wa.me`), o `null`
  /// si no es válido. Celular colombiano de 10 dígitos que empieza por 3 → antepone 57; con `+`
  /// o de 11 a 15 dígitos se respeta; cualquier otro caso es inválido.
  static String? normalizarTelefono(String? crudo) {
    if (crudo == null) return null;
    final texto = crudo.trim();
    final conMas = texto.startsWith('+');
    final digitos = texto.replaceAll(RegExp(r'[\s\-().+]'), '');
    if (!RegExp(r'^\d+$').hasMatch(digitos)) return null;
    final largo = digitos.length;
    if (!conMas && largo == 10 && digitos.startsWith('3')) {
      return '$_prefijoColombia$digitos';
    }
    return largo >= 11 && largo <= 15 ? digitos : null;
  }

  /// Primer nombre de un nombre completo, o `null` si viene vacío.
  static String? primerNombre(String? nombreCompleto) {
    final partes = (nombreCompleto ?? '').trim().split(RegExp(r'\s+'));
    return partes.first.isEmpty ? null : partes.first;
  }

  /// Mensaje para la reserva según su estado: recordatorio si está pendiente, "carro listo" si
  /// está completada; `null` para cualquier otro estado (no hay aviso que mandar).
  static String? mensaje(
    Reserva reserva, {
    required String sucursal,
    String? servicio,
    DateTime? ahora,
  }) {
    final nombre = primerNombre(reserva.clienteNombre);
    final saludo = nombre == null ? 'Hola' : 'Hola $nombre';
    final placa = reserva.vehiculoPlaca;
    switch (reserva.estado) {
      case ReservaEstado.pendiente:
        final inicio = _enBogota(reserva.fechaHoraInicio);
        final cuando = _cuando(inicio, _enBogota(ahora ?? DateTime.now()));
        final suPlaca = placa == null ? '' : ' (placa $placa)';
        return '$saludo, te esperamos $cuando a las ${Formato.hora(inicio)} '
            'en $sucursal para tu ${servicio ?? 'servicio'}$suPlaca.';
      case ReservaEstado.completada:
        final suCarro = placa == null ? 'tu carro' : 'tu carro $placa';
        return '$saludo, $suCarro ya está listo en $sucursal.';
      case ReservaEstado.enProgreso:
      case ReservaEstado.cancelada:
        return null;
    }
  }

  /// Enlace `wa.me` listo para abrir, o `null` si la reserva no tiene teléfono válido o su estado
  /// no admite aviso.
  static Uri? enlace(
    Reserva reserva, {
    required String sucursal,
    String? servicio,
    DateTime? ahora,
  }) {
    final telefono = normalizarTelefono(reserva.clienteTelefono);
    if (telefono == null) return null;
    final texto = mensaje(
      reserva,
      sucursal: sucursal,
      servicio: servicio,
      ahora: ahora,
    );
    if (texto == null) return null;
    return Uri.https('wa.me', '/$telefono', {'text': texto});
  }

  /// Bogotá es UTC-5 todo el año (sin horario de verano), así que basta restar el desfase.
  static DateTime _enBogota(DateTime instante) =>
      instante.toUtc().subtract(_desfaseBogota);

  static String _cuando(DateTime inicio, DateTime ahora) {
    final dias = DateTime.utc(
      inicio.year,
      inicio.month,
      inicio.day,
    ).difference(DateTime.utc(ahora.year, ahora.month, ahora.day)).inDays;
    return switch (dias) {
      0 => 'hoy',
      1 => 'mañana',
      _ => 'el ${Formato.fechaCorta(inicio)}',
    };
  }
}
