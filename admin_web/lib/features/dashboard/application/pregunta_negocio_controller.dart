import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';

class PreguntaNegocioState {
  const PreguntaNegocioState({
    this.respuesta,
    this.isLoading = false,
    this.errorMessage,
  });

  final RespuestaNegocio? respuesta;
  final bool isLoading;
  final String? errorMessage;
}

final negocioRepositoryProvider = Provider<NegocioRepository>((ref) {
  return NegocioRepository(dio: ref.watch(apiClientProvider).dio);
});

/// autoDispose: la respuesta vive lo que vive la tarjeta en el Dashboard.
final preguntaNegocioControllerProvider =
    NotifierProvider.autoDispose<
      PreguntaNegocioController,
      PreguntaNegocioState
    >(PreguntaNegocioController.new);

class PreguntaNegocioController
    extends AutoDisposeNotifier<PreguntaNegocioState> {
  @override
  PreguntaNegocioState build() => const PreguntaNegocioState();

  Future<void> preguntar(String pregunta) async {
    final limpia = pregunta.trim();
    if (limpia.isEmpty || state.isLoading) return;
    state = const PreguntaNegocioState(isLoading: true);
    try {
      final respuesta = await ref
          .read(negocioRepositoryProvider)
          .preguntar(limpia);
      state = PreguntaNegocioState(respuesta: respuesta);
    } on ApiException catch (e) {
      state = PreguntaNegocioState(errorMessage: e.message);
    } catch (_) {
      // Una respuesta mal formada no debe dejar el botón cargando para siempre.
      state = const PreguntaNegocioState(
        errorMessage: 'No pudimos consultar el negocio. Intenta de nuevo.',
      );
    }
  }
}
