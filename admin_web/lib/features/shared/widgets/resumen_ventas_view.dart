import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/terminos_provider.dart';

/// Renderiza un [ResumenVentas]: KPIs (ingresos, reservas completadas, ticket
/// promedio, servicio estrella) + ranking de servicios más pedidos con barras
/// proporcionales. Compartido entre `dashboard` y `reports` (mismo shape, dos
/// rangos de fecha distintos) — ver docs/specs/003-dashboard-reportes.md.
///
/// No es scrollable por sí mismo: el llamador lo pone dentro de su
/// `ListView`/`SingleChildScrollView`.
class ResumenVentasView extends ConsumerWidget {
  const ResumenVentasView({super.key, required this.resumen});

  final ResumenVentas resumen;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final t = ref.watch(terminosProvider);
    final scheme = Theme.of(context).colorScheme;
    final completadas = resumen.totalReservasCompletadas;
    final ticketPromedio = completadas == 0
        ? 0
        : resumen.ingresosTotales / completadas;
    final estrella = resumen.serviciosMasPedidos.isEmpty
        ? '—'
        : resumen.serviciosMasPedidos.first.nombreServicio;

    final kpis = [
      StatCard(
        icon: Icons.payments_outlined,
        label: 'Ingresos',
        value: Formato.moneda(resumen.ingresosTotales, resumen.moneda),
        valorContado: resumen.ingresosTotales,
        formato: (v) => Formato.moneda(v, resumen.moneda),
        caption: resumen.moneda,
        color: scheme.primary,
      ),
      StatCard(
        icon: t.iconoServicio,
        label: '${Terminos.capitalizar(t.servicios)} completados',
        value: '$completadas',
        valorContado: completadas,
        formato: (v) => '$v',
        caption: completadas == 1 ? 'reserva' : 'reservas',
        color: Theme.of(context).colorScheme.secondary,
      ),
      StatCard(
        icon: Icons.receipt_long_outlined,
        label: 'Ticket promedio',
        value: Formato.moneda(ticketPromedio, resumen.moneda),
        valorContado: ticketPromedio,
        formato: (v) => Formato.moneda(v, resumen.moneda),
        caption: 'por ${t.servicio}',
        color: IdentidadVisual.of(context).exito,
      ),
      StatCard(
        icon: Icons.star_outline_rounded,
        label: 'Servicio estrella',
        value: estrella,
        caption: 'el más pedido',
        color: IdentidadVisual.of(context).alerta,
      ),
    ];

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        LayoutBuilder(
          builder: (context, constraints) {
            final columnas = constraints.maxWidth >= LavaderoBreakpoints.kpis4
                ? 4
                : constraints.maxWidth >= LavaderoBreakpoints.kpis2
                ? 2
                : 1;
            const gap = LavaderoSpacing.md;
            final ancho =
                (constraints.maxWidth - gap * (columnas - 1)) / columnas;
            return Wrap(
              spacing: gap,
              runSpacing: gap,
              children: [
                for (var i = 0; i < kpis.length; i++)
                  SizedBox(
                    width: ancho,
                    child: ScrollReveal(index: i, child: kpis[i]),
                  ),
              ],
            );
          },
        ),
        const SizedBox(height: LavaderoSpacing.xl),
        const SectionHeader(
          title: 'Servicios más pedidos',
          subtitle: 'Reservas completadas por servicio',
        ),
        if (resumen.serviciosMasPedidos.isEmpty)
          LavaderoCard(
            child: EmptyState(
              minHeight: LavaderoSizes.emptyStateMinHeight,
              icon: t.iconoServicio,
              title: 'Aún no hay ${t.servicios} completados',
              message:
                  'Cuando tu equipo complete reservas en este rango, '
                  'verás aquí qué servicios se piden más.',
            ),
          )
        else
          ScrollReveal(
            index: kpis.length,
            child: _RankingServicios(servicios: resumen.serviciosMasPedidos),
          ),
      ],
    );
  }
}

class _RankingServicios extends StatelessWidget {
  const _RankingServicios({required this.servicios});

  final List<ServicioPopular> servicios;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final maximo = servicios
        .map((s) => s.cantidad)
        .fold<int>(1, (a, b) => b > a ? b : a);
    return LavaderoCard(
      padding: const EdgeInsets.symmetric(
        horizontal: LavaderoSpacing.lg,
        vertical: LavaderoSpacing.sm,
      ),
      child: Column(
        children: [
          for (var i = 0; i < servicios.length; i++) ...[
            if (i > 0) const Divider(height: LavaderoSizes.hairline),
            Padding(
              padding: const EdgeInsets.symmetric(vertical: LavaderoSpacing.md),
              child: Row(
                children: [
                  Container(
                    width: LavaderoSizes.avatarSm,
                    height: LavaderoSizes.avatarSm,
                    alignment: Alignment.center,
                    decoration: BoxDecoration(
                      gradient: i == 0
                          ? IdentidadVisual.of(context).marcaFuerte
                          : null,
                      color: i == 0 ? null : scheme.surfaceContainer,
                      borderRadius: BorderRadius.circular(LavaderoRadii.sm),
                    ),
                    child: Text(
                      '${i + 1}',
                      style: theme.textTheme.labelLarge?.copyWith(
                        color: i == 0
                            ? IdentidadVisual.of(context).sobreMarca
                            : scheme.onSurfaceVariant,
                      ),
                    ),
                  ),
                  const SizedBox(width: LavaderoSpacing.md),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          servicios[i].nombreServicio,
                          style: theme.textTheme.titleSmall,
                        ),
                        const SizedBox(height: LavaderoSpacing.sm),
                        _BarraProporcional(
                          fraccion: servicios[i].cantidad / maximo,
                          destacada: i == 0,
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(width: LavaderoSpacing.lg),
                  Text(
                    '${servicios[i].cantidad}',
                    style: theme.textTheme.titleMedium?.copyWith(
                      fontFeatures: LavaderoTypography.tabular,
                    ),
                  ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class _BarraProporcional extends StatelessWidget {
  const _BarraProporcional({required this.fraccion, required this.destacada});

  final double fraccion;
  final bool destacada;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return ClipRRect(
      borderRadius: BorderRadius.circular(LavaderoRadii.full),
      child: SizedBox(
        height: LavaderoSpacing.sm - LavaderoSpacing.xxs,
        width: double.infinity,
        // `expand`: sin él la parte llena recibía alto libre y medía 0.
        child: Stack(
          fit: StackFit.expand,
          children: [
            Positioned.fill(child: ColoredBox(color: scheme.surfaceContainer)),
            TweenAnimationBuilder<double>(
              tween: Tween(begin: 0, end: fraccion),
              duration: LavaderoMotion.slow,
              curve: LavaderoMotion.emphasized,
              builder: (context, value, _) => FractionallySizedBox(
                alignment: Alignment.centerLeft,
                widthFactor: value.clamp(0.02, 1),
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    gradient: destacada
                        ? IdentidadVisual.of(context).marca
                        : null,
                    color: destacada
                        ? null
                        : scheme.primary.withValues(alpha: 0.45),
                    borderRadius: BorderRadius.circular(LavaderoRadii.full),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
