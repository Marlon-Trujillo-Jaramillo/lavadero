import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';

/// Héroe de altura fija cuyo fondo ([child]) se mueve a `parallaxFactor` del
/// scroll, recortado a su caja. Se pinta con una transformación (sin layout por
/// cuadro) y con animaciones reducidas queda quieto.
class ParallaxHeroe extends StatefulWidget {
  const ParallaxHeroe({super.key, required this.child, this.alto = 280});

  final Widget child;
  final double alto;

  @override
  State<ParallaxHeroe> createState() => _ParallaxHeroeState();
}

class _ParallaxHeroeState extends State<ParallaxHeroe> {
  ScrollPosition? _position;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _position = MediaQuery.disableAnimationsOf(context)
        ? null
        : Scrollable.maybeOf(context)?.position;
  }

  @override
  Widget build(BuildContext context) {
    // El fondo mide `alto` más lo que se va a desplazar; arranca subido para no
    // dejar hueco y baja con el scroll.
    final extra = widget.alto * LavaderoMotion.parallaxFactor;
    final fondo = RepaintBoundary(
      child: OverflowBox(
        alignment: Alignment.bottomCenter,
        minHeight: widget.alto + extra,
        maxHeight: widget.alto + extra,
        child: SizedBox(height: widget.alto + extra, child: widget.child),
      ),
    );
    final position = _position;
    return SizedBox(
      height: widget.alto,
      width: double.infinity,
      child: ClipRect(
        child: position == null
            ? Transform.translate(offset: Offset(0, -extra), child: fondo)
            : AnimatedBuilder(
                animation: position,
                child: fondo,
                builder: (context, child) {
                  final scroll = position.hasPixels
                      ? position.pixels.clamp(0.0, widget.alto)
                      : 0.0;
                  return Transform.translate(
                    offset: Offset(
                      0,
                      -extra + scroll * LavaderoMotion.parallaxFactor,
                    ),
                    child: child,
                  );
                },
              ),
      ),
    );
  }
}
