import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'di/terminos_provider.dart';
import 'router/app_router.dart';

class AdminWebApp extends ConsumerWidget {
  const AdminWebApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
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
