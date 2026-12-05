import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import 'conteo_animado.dart';
import 'icon_badge.dart';
import 'lavadero_card.dart';

/// KPI: ícono en un badge tintado, etiqueta, valor grande con dígitos
/// tabulares y una línea opcional de contexto ("vs. ayer", "hoy"...).
class StatCard extends StatelessWidget {
  const StatCard({
    super.key,
    required this.icon,
    required this.label,
    required this.value,
    this.caption,
    this.color,
    this.onTap,
    this.valorContado,
    this.formato,
  }) : assert((valorContado == null) == (formato == null));

  final IconData icon;
  final String label;
  final String value;
  final String? caption;
  final Color? color;
  final VoidCallback? onTap;

  /// Si viene (con [formato]), la cifra cuenta hasta este número al aparecer
  /// en pantalla ([ConteoAnimado]); [value] queda como texto de respaldo.
  final num? valorContado;
  final String Function(num)? formato;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final estiloValor = theme.textTheme.headlineMedium?.copyWith(
      fontFeatures: LavaderoTypography.tabular,
    );
    return LavaderoCard(
      onTap: onTap,
      padding: const EdgeInsets.all(LavaderoSpacing.lg - LavaderoSpacing.xs),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            children: [
              IconBadge(icon: icon, color: color ?? scheme.primary),
              const Spacer(),
              if (onTap != null)
                Icon(
                  Icons.arrow_outward_rounded,
                  size: LavaderoSizes.iconMd,
                  color: scheme.onSurfaceVariant,
                ),
            ],
          ),
          const SizedBox(height: LavaderoSpacing.md),
          Text(
            label,
            style: theme.textTheme.labelLarge?.copyWith(
              color: scheme.onSurfaceVariant,
              fontWeight: FontWeight.w600,
            ),
          ),
          const SizedBox(height: LavaderoSpacing.xs),
          FittedBox(
            fit: BoxFit.scaleDown,
            alignment: Alignment.centerLeft,
            child: valorContado == null
                ? Text(value, style: estiloValor)
                : ConteoAnimado(
                    valor: valorContado!,
                    formato: formato!,
                    estilo: estiloValor,
                  ),
          ),
          if (caption != null) ...[
            const SizedBox(height: LavaderoSpacing.xs),
            Text(
              caption!,
              style: theme.textTheme.bodySmall?.copyWith(
                color: scheme.onSurfaceVariant,
              ),
            ),
          ],
        ],
      ),
    );
  }
}
