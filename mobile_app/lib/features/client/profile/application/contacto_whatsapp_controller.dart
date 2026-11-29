import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../../app/di/providers.dart';

/// Estado del celular y el consentimiento de WhatsApp del cliente (spec 015).
class ContactoWhatsappState {
  const ContactoWhatsappState({
    this.contacto,
    this.isLoading = false,
    this.errorMessage,
  });

  /// `null` mientras no se ha cargado (o si la carga falló).
  final ContactoCliente? contacto;
  final bool isLoading;
  final String? errorMessage;

  ContactoWhatsappState copyWith({
    ContactoCliente? contacto,
    bool? isLoading,
    String? errorMessage,
    bool clearError = false,
  }) {
    return ContactoWhatsappState(
      contacto: contacto ?? this.contacto,
      isLoading: isLoading ?? this.isLoading,
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
    );
  }
}

/// `autoDispose`: el dato es de la cuenta actual y solo se necesita mientras
/// la hoja está abierta; así nunca sobrevive a un cierre de sesión.
final contactoWhatsappControllerProvider =
    NotifierProvider.autoDispose<
      ContactoWhatsappController,
      ContactoWhatsappState
    >(ContactoWhatsappController.new);

class ContactoWhatsappController
    extends AutoDisposeNotifier<ContactoWhatsappState> {
  @override
  ContactoWhatsappState build() {
    Future.microtask(cargar);
    return const ContactoWhatsappState(isLoading: true);
  }

  Future<void> cargar() async {
    state = state.copyWith(isLoading: true, clearError: true);
    try {
      final contacto = await ref
          .read(contactoClienteRepositoryProvider)
          .obtener();
      state = state.copyWith(contacto: contacto, isLoading: false);
    } on ApiException catch (e) {
      state = state.copyWith(isLoading: false, errorMessage: e.message);
    }
  }

  /// Lanza [ApiException] para que el formulario muestre el error en su
  /// lugar (p. ej. "El celular debe tener 10 dígitos...").
  Future<ContactoCliente> guardar({
    required String telefono,
    required bool aceptaWhatsapp,
  }) async {
    final contacto = await ref
        .read(contactoClienteRepositoryProvider)
        .guardar(telefono: telefono, aceptaWhatsapp: aceptaWhatsapp);
    state = state.copyWith(contacto: contacto, clearError: true);
    return contacto;
  }
}
