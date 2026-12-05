import 'package:flutter/material.dart';
import '../theme/design_tokens.dart';
import '../theme/identidad_visual.dart';

/// Pill translúcida para usar ENCIMA de un degradado de marca (tarjetas
/// héroe): el color de contenido del degradado con transparencia, ícono
/// opcional y texto. Por defecto va sobre `profundo`; sobre `marcaFuerte`
/// usar [sobreMarcaFuerte].
class GlassPill extends StatelessWidget {
  const GlassPill({
    super.key,
    required this.label,
    this.icon,
    this.sobreMarcaFuerte = false,
  });

  final String label;
  final bool sobreMarcaFuerte;
  final IconData? icon;

  @override
  Widget build(BuildContext context) {
    final identidad = IdentidadVisual.of(context);
    final blanco = sobreMarcaFuerte
        ? identidad.sobreMarca
        : identidad.sobreProfundo;
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: LavaderoSpacing.smd,
        vertical: LavaderoSpacing.xs + LavaderoSpacing.xxs,
      ),
      decoration: BoxDecoration(
        color: blanco.withValues(alpha: 0.16),
        borderRadius: BorderRadius.circular(LavaderoRadii.full),
        border: Border.all(color: blanco.withValues(alpha: 0.24)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: LavaderoSizes.iconSm, color: blanco),
            const SizedBox(width: LavaderoSpacing.xs + LavaderoSpacing.xxs),
          ],
          Text(
            label,
            style: Theme.of(
              context,
            ).textTheme.labelMedium?.copyWith(color: blanco),
          ),
        ],
      ),
    );
  }
}
