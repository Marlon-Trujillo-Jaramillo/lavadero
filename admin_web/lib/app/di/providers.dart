import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../features/auth/application/admin_auth_controller.dart';
import 'environment.dart';

/// Composición de dependencias de `admin_web`, vía Riverpod — mismo patrón y
/// justificación que en `mobile_app/lib/app/di/providers.dart` (estándar
/// moderno de DI+estado en Flutter, testeable sin service locator global).
final environmentProvider = Provider<AppEnvironment>((ref) {
  throw UnimplementedError(
    'environmentProvider debe sobreescribirse en bootstrap() con un '
    'ProviderScope(overrides: [...]) antes de runApp.',
  );
});

final tokenStorageProvider = Provider<TokenStorage>((ref) => TokenStorage());

/// A diferencia de `mobile_app` (que tiene una pantalla `tenant_selection`
/// pública de búsqueda), en `admin_web` el dueño/super-admin ya conoce el
/// slug de su propio tenant, así que se captura directamente en el form de
/// login (ver `features/auth/presentation/admin_login_screen.dart`).
final selectedTenantSlugProvider = StateProvider<String?>((ref) => null);

final apiClientProvider = Provider<ApiClient>((ref) {
  final environment = ref.watch(environmentProvider);
  final tokenStorage = ref.watch(tokenStorageProvider);
  return ApiClient(
    baseUrl: environment.apiBaseUrl,
    tokenStorage: tokenStorage,
    tenantSlugProvider: () => ref.read(selectedTenantSlugProvider),
    onSessionExpired: () =>
        ref.read(adminAuthControllerProvider.notifier).handleSessionExpired(),
  );
});

final authRepositoryProvider = Provider<AuthRepository>((ref) {
  return AuthRepository(
    dio: ref.watch(apiClientProvider).dio,
    tokenStorage: ref.watch(tokenStorageProvider),
  );
});

final catalogRepositoryProvider = Provider<CatalogRepository>((ref) {
  return CatalogRepository(dio: ref.watch(apiClientProvider).dio);
});

final inventarioRepositoryProvider = Provider<InventarioRepository>((ref) {
  return InventarioRepository(dio: ref.watch(apiClientProvider).dio);
});

final conocimientoRepositoryProvider = Provider<ConocimientoRepository>((ref) {
  return ConocimientoRepository(dio: ref.watch(apiClientProvider).dio);
});

final datosRepositoryProvider = Provider<DatosRepository>((ref) {
  return DatosRepository(dio: ref.watch(apiClientProvider).dio);
});

final promocionRepositoryProvider = Provider<PromocionRepository>((ref) {
  return PromocionRepository(dio: ref.watch(apiClientProvider).dio);
});

final asistenteRepositoryProvider = Provider<AsistenteRepository>((ref) {
  return AsistenteRepository(dio: ref.watch(apiClientProvider).dio);
});

final facturacionRepositoryProvider = Provider<FacturacionRepository>((ref) {
  return FacturacionRepository(dio: ref.watch(apiClientProvider).dio);
});

final crmRepositoryProvider = Provider<CrmRepository>((ref) {
  return CrmRepository(dio: ref.watch(apiClientProvider).dio);
});

final empleadoRepositoryProvider = Provider<EmpleadoRepository>((ref) {
  return EmpleadoRepository(dio: ref.watch(apiClientProvider).dio);
});

final schedulingRepositoryProvider = Provider<SchedulingRepository>((ref) {
  return SchedulingRepository(dio: ref.watch(apiClientProvider).dio);
});

final tenantRepositoryProvider = Provider<TenantRepository>((ref) {
  return TenantRepository(dio: ref.watch(apiClientProvider).dio);
});

final pagoRepositoryProvider = Provider<PagoRepository>((ref) {
  return PagoRepository(dio: ref.watch(apiClientProvider).dio);
});

/// Abre una URL externa (hoy: el Web Checkout de Wompi) en una pestaña nueva. Devuelve `false`
/// si el navegador no la pudo abrir (p. ej. bloqueador de ventanas emergentes). Es un provider
/// para poder sustituirlo en tests sin depender del plugin.
typedef AbrirUrlExterna = Future<bool> Function(Uri uri);

final abrirUrlExternaProvider = Provider<AbrirUrlExterna>((ref) {
  return (uri) => launchUrl(uri, webOnlyWindowName: '_blank');
});
