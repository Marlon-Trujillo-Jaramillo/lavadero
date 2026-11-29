/// Celular del cliente y su consentimiento para avisos de su reserva por WhatsApp
/// (`/api/v1/clientes/me/contacto`, spec 015 fase 2).
class ContactoCliente {
  const ContactoCliente({
    this.telefono,
    this.aceptaWhatsapp = false,
    this.aceptaWhatsappEn,
  });

  factory ContactoCliente.fromJson(Map<String, dynamic> json) =>
      ContactoCliente(
        telefono: json['telefono'] as String?,
        aceptaWhatsapp: json['aceptaWhatsapp'] as bool? ?? false,
        aceptaWhatsappEn: json['aceptaWhatsappEn'] == null
            ? null
            : DateTime.parse(json['aceptaWhatsappEn'] as String),
      );

  /// Celular ya normalizado por el backend: 10 dígitos que empiezan por 3, o `+` con indicativo.
  final String? telefono;
  final bool aceptaWhatsapp;

  /// Cuándo aceptó; `null` si no ha aceptado (se limpia al retirar el consentimiento).
  final DateTime? aceptaWhatsappEn;

  /// Valida lo que escribe el cliente con el mismo criterio que el backend (`TelefonoCelular`):
  /// 10 dígitos que empiezan por 3, o internacional con `+` y de 11 a 15 dígitos. Se ignoran
  /// espacios, guiones y paréntesis. Devuelve el mensaje de error, o `null` si es válido o está
  /// vacío y [obligatorio] es `false`.
  static String? validarTelefono(String? texto, {bool obligatorio = false}) {
    final limpio = (texto ?? '').replaceAll(RegExp(r'[\s\-().]'), '');
    if (limpio.isEmpty) {
      return obligatorio ? 'Ingresa tu celular para recibir avisos' : null;
    }
    final valido =
        RegExp(r'^3\d{9}$').hasMatch(limpio) ||
        RegExp(r'^\+\d{11,15}$').hasMatch(limpio);
    return valido
        ? null
        : 'Escribe un celular de 10 dígitos que empiece por 3 '
              '(ej. 300 123 4567) o internacional con +';
  }

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is ContactoCliente &&
          other.telefono == telefono &&
          other.aceptaWhatsapp == aceptaWhatsapp &&
          other.aceptaWhatsappEn == aceptaWhatsappEn;

  @override
  int get hashCode => Object.hash(telefono, aceptaWhatsapp, aceptaWhatsappEn);

  @override
  String toString() =>
      'ContactoCliente(telefono: $telefono, aceptaWhatsapp: $aceptaWhatsapp)';
}
