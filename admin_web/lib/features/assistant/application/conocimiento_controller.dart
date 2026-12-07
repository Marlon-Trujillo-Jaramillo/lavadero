import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';

class ConocimientoState {
  const ConocimientoState({
    this.documentos = const [],
    this.isLoading = false,
    this.cargaExitosa = false,
    this.loadErrorMessage,
    this.deleteErrorMessage,
    this.fragmentos = const [],
    this.isProbing = false,
    this.pruebaRealizada = false,
    this.probeErrorMessage,
  });

  final List<DocumentoConocimiento> documentos;
  final bool isLoading;

  /// Solo una respuesta exitosa puede mostrar el estado vacío de documentos.
  final bool cargaExitosa;
  final String? loadErrorMessage;
  final String? deleteErrorMessage;
  final List<FragmentoEncontrado> fragmentos;
  final bool isProbing;

  /// Distingue la pantalla inicial de una búsqueda terminada sin resultados.
  final bool pruebaRealizada;
  final String? probeErrorMessage;

  ConocimientoState copyWith({
    List<DocumentoConocimiento>? documentos,
    bool? isLoading,
    bool? cargaExitosa,
    String? loadErrorMessage,
    bool clearLoadError = false,
    String? deleteErrorMessage,
    bool clearDeleteError = false,
    List<FragmentoEncontrado>? fragmentos,
    bool? isProbing,
    bool? pruebaRealizada,
    String? probeErrorMessage,
    bool clearProbeError = false,
  }) {
    return ConocimientoState(
      documentos: documentos ?? this.documentos,
      isLoading: isLoading ?? this.isLoading,
      cargaExitosa: cargaExitosa ?? this.cargaExitosa,
      loadErrorMessage: clearLoadError
          ? null
          : (loadErrorMessage ?? this.loadErrorMessage),
      deleteErrorMessage: clearDeleteError
          ? null
          : (deleteErrorMessage ?? this.deleteErrorMessage),
      fragmentos: fragmentos ?? this.fragmentos,
      isProbing: isProbing ?? this.isProbing,
      pruebaRealizada: pruebaRealizada ?? this.pruebaRealizada,
      probeErrorMessage: clearProbeError
          ? null
          : (probeErrorMessage ?? this.probeErrorMessage),
    );
  }
}

final conocimientoControllerProvider =
    NotifierProvider<ConocimientoController, ConocimientoState>(
      ConocimientoController.new,
    );

class ConocimientoController extends Notifier<ConocimientoState> {
  ConocimientoRepository get _repo => ref.read(conocimientoRepositoryProvider);

  @override
  ConocimientoState build() {
    Future.microtask(cargar);
    return const ConocimientoState(isLoading: true);
  }

  Future<void> cargar() async {
    state = state.copyWith(
      isLoading: true,
      cargaExitosa: false,
      clearLoadError: true,
    );
    try {
      final documentos = await _repo.listar();
      state = state.copyWith(
        documentos: documentos,
        isLoading: false,
        cargaExitosa: true,
      );
    } on ApiException catch (e) {
      state = state.copyWith(isLoading: false, loadErrorMessage: e.message);
    }
  }

  /// El diálogo conserva el error de guardado para mostrarlo junto al formulario.
  Future<void> guardar({
    String? id,
    required String titulo,
    required CategoriaConocimiento categoria,
    required String contenido,
    required bool activo,
  }) async {
    if (id == null) {
      await _repo.crear(
        titulo: titulo,
        categoria: categoria,
        contenido: contenido,
        activo: activo,
      );
    } else {
      await _repo.actualizar(
        id: id,
        titulo: titulo,
        categoria: categoria,
        contenido: contenido,
        activo: activo,
      );
    }
    await cargar();
  }

  Future<void> eliminar(String id) async {
    if (state.isLoading) return;
    state = state.copyWith(isLoading: true, clearDeleteError: true);
    try {
      await _repo.eliminar(id);
      await cargar();
    } on ApiException catch (e) {
      state = state.copyWith(isLoading: false, deleteErrorMessage: e.message);
    }
  }

  Future<void> probar(String pregunta) async {
    final limpia = pregunta.trim();
    if (limpia.isEmpty || limpia.length > 500 || state.isProbing) return;
    state = state.copyWith(
      fragmentos: const [],
      isProbing: true,
      pruebaRealizada: false,
      clearProbeError: true,
    );
    try {
      final fragmentos = await _repo.probar(limpia);
      state = state.copyWith(
        fragmentos: fragmentos,
        isProbing: false,
        pruebaRealizada: true,
      );
    } on ApiException catch (e) {
      state = state.copyWith(isProbing: false, probeErrorMessage: e.message);
    }
  }
}
