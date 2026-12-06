import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../features/auth/application/admin_auth_controller.dart';
import 'di/modo_demo.dart';

import 'di/terminos_provider.dart';
import 'router/app_router.dart';

class AdminWebApp extends ConsumerWidget {
  const AdminWebApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    ref.listen(negocioActualProvider, (_, negocio) {
      final ajena = esSesionAjenaAlDemo(
        demo: modoDemo,
        negocio: negocio.valueOrNull?.vertical,
        compilada: Vertical.deCompilacion,
      );
      if (ajena) ref.read(adminAuthControllerProvider.notifier).logout();
    });
    final router = ref.watch(routerProvider);
    final t = ref.watch(terminosProvider);
    final tema = ref.watch(temaProvider);
    return MaterialApp.router(
      title: '${t.nombreApp} Admin',
      debugShowCheckedModeBanner: false,
      theme: tema.claro,
      darkTheme: tema.oscuro,
      themeMode: tema.modo,
      routerConfig: router,
    );
  }
}
