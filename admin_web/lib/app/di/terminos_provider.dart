import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../features/auth/application/admin_auth_controller.dart';
import 'providers.dart';

/// Negocio de la sesión, con su vertical (spec 017). `null` sin sesión, para
/// SUPER_ADMIN (no tiene negocio) o si la consulta falla: la app nunca se
/// bloquea por esto.
final negocioActualProvider = FutureProvider<TenantSummary?>((ref) async {
  final tenantId = ref.watch(
    adminAuthControllerProvider.select(
      (s) => s is AdminAuthAuthenticated ? s.user.tenantId : null,
    ),
  );
  if (tenantId == null) return null;
  try {
    return await ref.watch(tenantRepositoryProvider).negocioActual();
  } on ApiException {
    return null;
  }
});

/// Vertical que manda en la app: la del negocio con sesión; si no, la de la
/// compilación (`--dart-define=VERTICAL`).
final verticalActualProvider = Provider<Vertical>((ref) {
  final vertical = ref.watch(negocioActualProvider).valueOrNull?.vertical;
  return vertical ?? Vertical.deCompilacion;
});

/// Palabras de la vertical actual (spec 017).
final terminosProvider = Provider<Terminos>(
  (ref) => Terminos.de(ref.watch(verticalActualProvider)),
);

/// Tema de la vertical actual (spec 019): cambia en caliente al iniciar o
/// cerrar sesión; la barbería fuerza modo oscuro.
final temaProvider = Provider<TemaVertical>(
  (ref) => LavaderoTheme.de(ref.watch(verticalActualProvider)),
);
