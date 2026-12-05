import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import '../theme/identidad_visual.dart';

/// Avatar circular con iniciales y un color estable derivado del nombre
/// (la misma persona siempre tiene el mismo color).
class AvatarInitials extends StatelessWidget {
  const AvatarInitials({
    super.key,
    required this.name,
    this.size = LavaderoSizes.avatarMd,
  });

  final String name;
  final double size;

  String get _initials {
    final parts = name
        .split(RegExp(r'[\s@._-]+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return '?';
    final first = parts.first.characters.first;
    final second = parts.length > 1 ? parts[1].characters.first : '';
    return (first + second).toUpperCase();
  }

  @override
  Widget build(BuildContext context) {
    final identidad = IdentidadVisual.of(context);
    final palette = [
      identidad.colorMarca,
      identidad.colorAcento,
      identidad.exito,
      identidad.alerta,
      identidad.info,
      identidad.siempreOscura
          ? identidad.sobreProfundo
          : identidad.profundo.colors.first,
    ];
    final color = palette[name.hashCode.abs() % palette.length];
    return Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: color.withValues(alpha: 0.14),
      ),
      child: Text(
        _initials,
        style: Theme.of(context).textTheme.labelLarge?.copyWith(
          color: color,
          fontSize: size * 0.36,
          fontWeight: FontWeight.w800,
        ),
      ),
    );
  }
}
