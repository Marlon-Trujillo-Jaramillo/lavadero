import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';

class PreguntaDatosState {
  const PreguntaDatosState({
    this.respuesta,
    this.isLoading = false,
    this.errorMessage,
  });

  final RespuestaDatos? respuesta;
  final bool isLoading;
  final String? errorMessage;
}

/// autoDispose: la respuesta vive lo que vive la vista (si Reportes muestra un error y la vista
/// se desmonta, no queda una respuesta sin su pregunta).
final preguntaDatosControllerProvider =
    NotifierProvider.autoDispose<PreguntaDatosController, PreguntaDatosState>(
      PreguntaDatosController.new,
    );

class PreguntaDatosController extends AutoDisposeNotifier<PreguntaDatosState> {
  @override
  PreguntaDatosState build() => const PreguntaDatosState();

  Future<void> preguntar(String pregunta) async {
    final limpia = pregunta.trim();
    if (limpia.isEmpty || state.isLoading) return;
    state = const PreguntaDatosState(isLoading: true);
    try {
      final respuesta = await ref
          .read(datosRepositoryProvider)
          .preguntar(limpia);
      state = PreguntaDatosState(respuesta: respuesta);
    } on ApiException catch (e) {
      state = PreguntaDatosState(errorMessage: e.message);
    }
  }
}
