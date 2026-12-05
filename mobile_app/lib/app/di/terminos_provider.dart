import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../features/auth/application/auth_controller.dart';
import 'providers.dart';

/// Negocio de la sesión, con su vertical (spec 017). `null` sin sesión o si la
/// consulta falla: la app nunca se bloquea por esto.
final negocioActualProvider = FutureProvider<TenantSummary?>((ref) async {
  final tenantId = ref.watch(
    authControllerProvider.select(
      (s) => s is AuthAuthenticated ? s.user.tenantId : null,
    ),
  );
  if (tenantId == null) return null;
  try {
    return await ref.watch(tenantRepositoryProvider).negocioActual();
  } on ApiException {
    return null;
  }
});

/// Vertical que manda en la app: la del negocio con sesión; si no, la del negocio
/// elegido en la búsqueda; si no, la de la compilación (`--dart-define=VERTICAL`).
final verticalActualProvider = Provider<Vertical>((ref) {
  final vertical =
      ref.watch(negocioActualProvider).valueOrNull?.vertical ??
      ref.watch(selectedTenantVerticalProvider);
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
