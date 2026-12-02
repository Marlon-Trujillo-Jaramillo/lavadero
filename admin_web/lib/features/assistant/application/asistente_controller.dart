import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';

/// Simulador del asistente: el dueño elige un cliente del CRM y chatea como
/// si fuera él. Las reservas que haga el asistente son reales (aparecen en la
/// agenda), igual que las que haría ese cliente desde WhatsApp.
class AsistenteState {
  const AsistenteState({
    this.clientes = const [],
    this.clienteId,
    this.mensajes = const [],
    this.cargandoClientes = false,
    this.enviando = false,
    this.ultimaConIa,
    this.errorMessage,
  });

  final List<ClienteCrm> clientes;
  final String? clienteId;
  final List<MensajeAsistente> mensajes;
  final bool cargandoClientes;
  final bool enviando;

  /// `null` hasta la primera respuesta; luego si la última fue con IA.
  final bool? ultimaConIa;
  final String? errorMessage;

  ClienteCrm? get cliente {
    for (final c in clientes) {
      if (c.id == clienteId) return c;
    }
    return null;
  }

  AsistenteState copyWith({
    List<ClienteCrm>? clientes,
    String? clienteId,
    List<MensajeAsistente>? mensajes,
    bool? cargandoClientes,
    bool? enviando,
    bool? ultimaConIa,
    bool limpiarUltima = false,
    String? errorMessage,
    bool clearError = false,
  }) {
    return AsistenteState(
      clientes: clientes ?? this.clientes,
      clienteId: clienteId ?? this.clienteId,
      mensajes: mensajes ?? this.mensajes,
      cargandoClientes: cargandoClientes ?? this.cargandoClientes,
      enviando: enviando ?? this.enviando,
      ultimaConIa: limpiarUltima ? null : (ultimaConIa ?? this.ultimaConIa),
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
    );
  }
}

final asistenteControllerProvider =
    NotifierProvider<AsistenteController, AsistenteState>(
      AsistenteController.new,
    );

class AsistenteController extends Notifier<AsistenteState> {
  @override
  AsistenteState build() {
    Future.microtask(cargarClientes);
    return const AsistenteState(cargandoClientes: true);
  }

  Future<void> cargarClientes() async {
    state = state.copyWith(cargandoClientes: true, clearError: true);
    try {
      final pagina = await ref.read(crmRepositoryProvider).clientes();
      state = state.copyWith(
        clientes: pagina.clientes,
        clienteId: state.clienteId ?? pagina.clientes.firstOrNull?.id,
        cargandoClientes: false,
      );
    } on ApiException catch (e) {
      state = state.copyWith(cargandoClientes: false, errorMessage: e.message);
    }
  }

  /// Cambiar de cliente empieza una conversación nueva.
  void elegirCliente(String clienteId) {
    if (clienteId == state.clienteId) return;
    state = state.copyWith(
      clienteId: clienteId,
      mensajes: const [],
      limpiarUltima: true,
      clearError: true,
    );
  }

  void reiniciar() {
    state = state.copyWith(
      mensajes: const [],
      limpiarUltima: true,
      clearError: true,
    );
  }

  Future<void> enviar(String texto) async {
    final mensaje = texto.trim();
    final clienteId = state.clienteId;
    if (mensaje.isEmpty || clienteId == null || state.enviando) return;

    final historial = state.mensajes;
    state = state.copyWith(
      mensajes: [
        ...historial,
        MensajeAsistente(autor: AutorMensaje.cliente, texto: mensaje),
      ],
      enviando: true,
      clearError: true,
    );
    try {
      final respuesta = await ref
          .read(asistenteRepositoryProvider)
          .simular(
            clienteId: clienteId,
            historial: historial,
            mensaje: mensaje,
          );
      // Si cambió de cliente mientras esperaba, la respuesta ya no aplica.
      if (state.clienteId != clienteId) return;
      state = state.copyWith(
        mensajes: [
          ...state.mensajes,
          MensajeAsistente(
            autor: AutorMensaje.asistente,
            texto: respuesta.texto,
            firma: respuesta.firma,
          ),
        ],
        enviando: false,
        ultimaConIa: respuesta.conIa,
      );
    } on ApiException catch (e) {
      // El mensaje no llegó: se quita para que reintentar no lo duplique.
      state = state.copyWith(
        mensajes: historial,
        enviando: false,
        errorMessage: e.message,
      );
    }
  }
}
