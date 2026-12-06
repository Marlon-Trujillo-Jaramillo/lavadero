import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import '../theme/identidad_visual.dart';

/// Inclina [child] en 3D hacia el puntero, con un brillo que lo sigue
/// (spec 023). Con mouse responde al pasar por encima; en pantallas táctiles,
/// al mantener presionado y mover el dedo (no compite con el scroll). Al
/// soltar o salir, vuelve a plano con una curva suave. Con animaciones
/// reducidas no hace nada.
class InclinacionPuntero extends StatefulWidget {
  const InclinacionPuntero({
    super.key,
    required this.child,
    this.borderRadius = const BorderRadius.all(
      Radius.circular(LavaderoRadii.lg),
    ),
  });

  final Widget child;

  /// Recorte del brillo, igual al de la tarjeta.
  final BorderRadius borderRadius;

  @override
  State<InclinacionPuntero> createState() => _InclinacionPunteroState();
}

class _InclinacionPunteroState extends State<InclinacionPuntero> {
  /// Puntero normalizado a [-1, 1]; `null` = en reposo.
  final _puntero = ValueNotifier<Offset?>(null);

  @override
  void dispose() {
    _puntero.dispose();
    super.dispose();
  }

  void _seguir(Offset local, Size tamano) {
    if (tamano.isEmpty) return;
    _puntero.value = Offset(
      ((local.dx / tamano.width) * 2 - 1).clamp(-1.0, 1.0),
      ((local.dy / tamano.height) * 2 - 1).clamp(-1.0, 1.0),
    );
  }

  void _soltar() => _puntero.value = null;

  @override
  Widget build(BuildContext context) {
    if (MediaQuery.disableAnimationsOf(context)) return widget.child;
    final brillo = IdentidadVisual.of(context).sobreProfundo;
    return LayoutBuilder(
      builder: (context, caja) => MouseRegion(
        onHover: (e) => _seguir(e.localPosition, caja.biggest),
        onExit: (_) => _soltar(),
        child: GestureDetector(
          onLongPressStart: (d) => _seguir(d.localPosition, caja.biggest),
          onLongPressMoveUpdate: (d) => _seguir(d.localPosition, caja.biggest),
          onLongPressEnd: (_) => _soltar(),
          onLongPressCancel: _soltar,
          child: ValueListenableBuilder<Offset?>(
            valueListenable: _puntero,
            child: widget.child,
            builder: (context, puntero, child) => TweenAnimationBuilder<Offset>(
              tween: Tween(end: puntero ?? Offset.zero),
              duration: puntero == null
                  ? LavaderoMotion.slow
                  : LavaderoMotion.fast,
              curve: LavaderoMotion.emphasized,
              child: child,
              builder: (context, p, child) => Transform(
                alignment: Alignment.center,
                transform: Matrix4.identity()
                  ..setEntry(3, 2, LavaderoMotion.perspectiva)
                  ..rotateX(-p.dy * LavaderoMotion.inclinacionMax)
                  ..rotateY(p.dx * LavaderoMotion.inclinacionMax),
                child: Stack(
                  children: [
                    child!,
                    // En reposo no hay brillo: no se pinta nada encima.
                    if (p != Offset.zero)
                      Positioned.fill(
                        child: IgnorePointer(
                          child: ClipRRect(
                            borderRadius: widget.borderRadius,
                            child: DecoratedBox(
                              decoration: BoxDecoration(
                                gradient: RadialGradient(
                                  center: Alignment(p.dx, p.dy),
                                  radius: 0.9,
                                  colors: [
                                    brillo.withValues(
                                      alpha: 0.16 * p.distance.clamp(0.0, 1.0),
                                    ),
                                    brillo.withValues(alpha: 0),
                                  ],
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
