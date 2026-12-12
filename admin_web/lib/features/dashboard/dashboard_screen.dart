import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../app/di/terminos_provider.dart';
import '../shared/widgets/resumen_ventas_view.dart';
import 'application/dashboard_controller.dart';
import 'widgets/pregunta_negocio_view.dart';
import 'widgets/tendencia_ventas.dart';

/// Resumen de hoy: saludo, KPIs (ingresos, lavados, ticket promedio, servicio
/// estrella) y ranking de servicios. Consume `/api/v1/agenda/reportes/resumen`.
class DashboardScreen extends ConsumerWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final state = ref.watch(dashboardControllerProvider);
    final controller = ref.read(dashboardControllerProvider.notifier);
    final hoy = DateTime.now();

    // El ListView ocupa todo el ancho (la rueda del mouse scrollea en
    // cualquier parte) y el contenido va en la misma columna centrada que el
    // resto de secciones (AdminPage), alineado con el título de la barra.
    return ListView(
      padding: const EdgeInsets.all(LavaderoSpacing.xl),
      children: [
        Align(
          alignment: Alignment.topCenter,
          child: ConstrainedBox(
            constraints: const BoxConstraints(
              maxWidth: LavaderoSizes.contentMaxWidth,
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                _Saludo(fecha: hoy, terminos: ref.watch(terminosProvider)),
                const SizedBox(height: LavaderoSpacing.lg),
                _contenido(state, controller),
                const SizedBox(height: LavaderoSpacing.lg),
                const PreguntaNegocioView(),
              ],
            ),
          ),
        ),
      ],
    );
  }

  Widget _contenido(DashboardState state, DashboardController controller) {
    return switch (state) {
      DashboardState(isLoading: true) => const _DashboardSkeleton(),
      DashboardState(errorMessage: final message?) => ErrorBanner(
        message: message,
        onRetry: controller.cargar,
      ),
      DashboardState(
        resumen: final resumen?,
        :final serie,
        :final resumenAyer,
      ) =>
        Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            ResumenVentasView(resumen: resumen),
            if (serie.length >= 2) ...[
              const SizedBox(height: LavaderoSpacing.lg),
              ScrollReveal(
                child: TendenciaVentas(
                  serie: serie,
                  hoy: resumen,
                  ayer: resumenAyer,
                ),
              ),
            ],
          ],
        ),
      _ => const SizedBox.shrink(),
    };
  }
}

/// Tarjeta héroe con el saludo según la hora y la fecha de hoy.
class _Saludo extends StatelessWidget {
  const _Saludo({required this.fecha, required this.terminos});

  final DateTime fecha;
  final Terminos terminos;

  String get _saludo => switch (fecha.hour) {
    < 12 => 'Buenos días',
    < 19 => 'Buenas tardes',
    _ => 'Buenas noches',
  };

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final identidad = IdentidadVisual.of(context);
    return ClipRRect(
      borderRadius: BorderRadius.circular(LavaderoRadii.lg),
      child: Stack(
        children: [
          ParallaxHeroe(
            alto: LavaderoSizes.avatarLg * 3,
            child: DecoratedBox(
              decoration: BoxDecoration(gradient: identidad.profundo),
            ),
          ),
          Positioned.fill(
            child: Padding(
              padding: const EdgeInsets.all(LavaderoSpacing.xl),
              child: Row(
                children: [
                  Expanded(
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _saludo,
                          style: textTheme.headlineMedium?.copyWith(
                            color: identidad.sobreProfundo,
                          ),
                        ),
                        const SizedBox(height: LavaderoSpacing.xs),
                        Text(
                          'Así va tu ${terminos.negocio} hoy, ${Formato.fechaCorta(fecha)}.',
                          style: textTheme.bodyLarge?.copyWith(
                            color: identidad.sobreProfundoSuave,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const LavaderoLogo(size: LavaderoSizes.logoLg, onDark: true),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _DashboardSkeleton extends StatelessWidget {
  const _DashboardSkeleton();

  @override
  Widget build(BuildContext context) {
    return SkeletonScope(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Wrap(
            spacing: LavaderoSpacing.md,
            runSpacing: LavaderoSpacing.md,
            children: [
              for (var i = 0; i < 4; i++)
                const SizedBox(
                  width: LavaderoSizes.skeletonKpiWidth,
                  child: Skeleton(
                    height: LavaderoSizes.skeletonKpiHeight,
                    radius: LavaderoRadii.lg,
                  ),
                ),
            ],
          ),
          const SizedBox(height: LavaderoSpacing.xl),
          const Skeleton(
            height: LavaderoSizes.skeletonPanelHeight,
            radius: LavaderoRadii.lg,
          ),
        ],
      ),
    );
  }
}
