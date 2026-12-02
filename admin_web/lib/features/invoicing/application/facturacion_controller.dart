import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';
import '../../auth/application/admin_auth_controller.dart';

/// Facturación electrónica: datos fiscales, servicios por facturar y facturas
/// emitidas. Facturar o reintentar recarga ambas listas (el servicio pasa de
/// "por facturar" a "emitidas").
class FacturacionState {
  const FacturacionState({
    this.estado,
    this.porFacturar = const [],
    this.facturas = const [],
    this.facturando = const {},
    this.isLoading = false,
    this.errorMessage,
  });

  final EstadoFacturacion? estado;
  final List<ReservaPorFacturar> porFacturar;
  final List<Factura> facturas;

  /// Reservas que se están facturando ahora (su botón muestra el spinner).
  final Set<String> facturando;
  final bool isLoading;
  final String? errorMessage;

  bool get configurada => estado?.datos != null;

  FacturacionState copyWith({
    EstadoFacturacion? estado,
    List<ReservaPorFacturar>? porFacturar,
    List<Factura>? facturas,
    Set<String>? facturando,
    bool? isLoading,
    String? errorMessage,
    bool clearError = false,
  }) {
    return FacturacionState(
      estado: estado ?? this.estado,
      porFacturar: porFacturar ?? this.porFacturar,
      facturas: facturas ?? this.facturas,
      facturando: facturando ?? this.facturando,
      isLoading: isLoading ?? this.isLoading,
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
    );
  }
}

/// Los datos fiscales (NIT, resolución) son solo del dueño (ADMIN_TENANT); el
/// admin de sucursal factura los servicios de su sucursal.
final puedeConfigurarFacturacionProvider = Provider<bool>((ref) {
  final auth = ref.watch(adminAuthControllerProvider);
  return auth is AdminAuthAuthenticated &&
      auth.user.hasRole(UserRole.adminTenant);
});

final facturacionControllerProvider =
    NotifierProvider<FacturacionController, FacturacionState>(
      FacturacionController.new,
    );

class FacturacionController extends Notifier<FacturacionState> {
  @override
  FacturacionState build() {
    Future.microtask(cargar);
    return const FacturacionState(isLoading: true);
  }

  FacturacionRepository get _repo => ref.read(facturacionRepositoryProvider);

  Future<void> cargar() async {
    state = state.copyWith(isLoading: true, clearError: true);
    try {
      final estado = await _repo.estado();
      if (estado.datos == null) {
        state = state.copyWith(estado: estado, isLoading: false);
        return;
      }
      final resultados = await Future.wait([
        _repo.porFacturar(),
        _repo.facturas(),
      ]);
      state = state.copyWith(
        estado: estado,
        porFacturar: resultados[0] as List<ReservaPorFacturar>,
        facturas: resultados[1] as List<Factura>,
        isLoading: false,
      );
    } on ApiException catch (e) {
      state = state.copyWith(isLoading: false, errorMessage: e.message);
    }
  }

  /// Factura un servicio (o reintenta una factura que no fue aceptada).
  Future<void> facturar(String reservaId, {ClienteFactura? cliente}) async {
    if (state.facturando.contains(reservaId)) return;
    state = state.copyWith(
      facturando: {...state.facturando, reservaId},
      clearError: true,
    );
    try {
      await _repo.facturar(reservaId, cliente: cliente);
      await cargar();
    } on ApiException catch (e) {
      state = state.copyWith(errorMessage: e.message);
    } finally {
      state = state.copyWith(
        facturando: {...state.facturando}..remove(reservaId),
      );
    }
  }

  /// Lanza [ApiException] para que el formulario muestre el error.
  Future<void> guardarDatos({
    required String nit,
    required String razonSocial,
    required String resolucion,
    required String prefijo,
    required int rangoDesde,
    required int rangoHasta,
    required double porcentajeIva,
  }) async {
    await _repo.guardarDatos(
      nit: nit,
      razonSocial: razonSocial,
      resolucion: resolucion,
      prefijo: prefijo,
      rangoDesde: rangoDesde,
      rangoHasta: rangoHasta,
      porcentajeIva: porcentajeIva,
    );
    await cargar();
  }
}
