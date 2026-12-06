import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter/material.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/terminos_provider.dart';

/// Tarjeta de servicio con foto para el inicio (spec 023): la foto a sangre,
/// un velo abajo con nombre, duración y precio en el acento. Se inclina hacia
/// el puntero y se hunde al tocarla. Tocarla lleva a reservar ese servicio.
class ServicioCard extends ConsumerWidget {
  const ServicioCard({
    super.key,
    required this.servicio,
    required this.imagen,
    required this.onTap,
  });

  final ServiceItem servicio;
  final ImageProvider imagen;
  final VoidCallback onTap;

  static const _radio = BorderRadius.all(Radius.circular(LavaderoRadii.lg));

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final terminos = ref.watch(terminosProvider);
    final theme = Theme.of(context);
    final blanco = IdentidadVisual.of(context).sobreProfundo;
    final velo = theme.colorScheme.scrim;
    return Pressable(
      onTap: onTap,
      borderRadius: _radio,
      semanticLabel:
          'Reservar ${servicio.nombre}, ${servicio.duracionTexto}, '
          '${servicio.precioTexto}',
      child: InclinacionPuntero(
        borderRadius: _radio,
        child: ClipRRect(
          borderRadius: _radio,
          child: SizedBox(
            height: LavaderoSizes.tarjetaFotoAlto,
            child: Stack(
              fit: StackFit.expand,
              children: [
                Image(
                  image: imagen,
                  fit: BoxFit.cover,
                  excludeFromSemantics: true,
                ),
                DecoratedBox(
                  decoration: BoxDecoration(
                    gradient: LinearGradient(
                      begin: Alignment.topCenter,
                      end: Alignment.bottomCenter,
                      stops: const [0.2, 0.55, 1],
                      colors: [
                        velo.withValues(alpha: 0.05),
                        velo.withValues(alpha: 0.55),
                        velo.withValues(alpha: 0.92),
                      ],
                    ),
                  ),
                ),
                Positioned(
                  top: LavaderoSpacing.smd,
                  left: LavaderoSpacing.smd,
                  child: GlassPill(
                    icon: servicio.iconoCon(terminos),
                    label: servicio.duracionTexto,
                  ),
                ),
                Positioned(
                  left: LavaderoSpacing.md,
                  right: LavaderoSpacing.md,
                  bottom: LavaderoSpacing.md,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        servicio.nombre,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.titleMedium?.copyWith(
                          color: blanco,
                        ),
                      ),
                      const SizedBox(height: LavaderoSpacing.xxs),
                      Text(
                        servicio.precioTexto,
                        style: theme.textTheme.titleMedium?.copyWith(
                          color: IdentidadVisual.of(context).acento,
                          fontFeatures: LavaderoTypography.tabular,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
