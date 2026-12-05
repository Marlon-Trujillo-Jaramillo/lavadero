import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import '../theme/identidad_visual.dart';
import 'lavadero_logo.dart';

/// Pantalla de espera de marca mientras se restaura la sesión al abrir (o
/// recargar) la app. Mejor que un blanco: confirma que la app está viva.
class LavaderoSplash extends StatelessWidget {
  const LavaderoSplash({super.key});

  @override
  Widget build(BuildContext context) {
    final identidad = IdentidadVisual.of(context);
    return Scaffold(
      body: DecoratedBox(
        decoration: BoxDecoration(gradient: identidad.profundo),
        child: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const LavaderoLogo(size: LavaderoSizes.logoXl, onDark: true),
              const SizedBox(height: LavaderoSpacing.xl),
              SizedBox.square(
                dimension: LavaderoSizes.iconLg,
                child: CircularProgressIndicator(
                  strokeWidth: 2.5,
                  color: identidad.sobreProfundo,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
