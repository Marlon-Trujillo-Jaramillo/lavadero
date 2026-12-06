import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';

/// Héroe a sangre con una foto (spec 023). Al bajar, la foto va más lenta que
/// el contenido (parallax) y gana un poco de zoom; con mouse, se desplaza unos
/// píxeles siguiendo al puntero. Un velo oscuro de arriba y abajo deja el texto
/// de [child] legible y funde la foto con el fondo de la página.
///
/// Solo transforma (sin layout por cuadro) dentro de un `RepaintBoundary`. Con
/// animaciones reducidas la foto queda quieta.
class HeroeFoto extends StatefulWidget {
  /// Fracción del alto, desde arriba, donde todavía es seguro poner texto
  /// blanco: [child] debe dejar libre lo que queda debajo.
  static const double zonaTexto = 0.78;

  const HeroeFoto({
    super.key,
    required this.imagen,
    required this.alto,
    required this.child,
  });

  final ImageProvider imagen;
  final double alto;
  final Widget child;

  @override
  State<HeroeFoto> createState() => _HeroeFotoState();
}

class _HeroeFotoState extends State<HeroeFoto> {
  ScrollPosition? _position;
  bool _animar = true;

  /// Puntero normalizado a [-1, 1] en cada eje; cero sin mouse encima.
  final _puntero = ValueNotifier<Offset>(Offset.zero);

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _animar = !MediaQuery.disableAnimationsOf(context);
    _position = _animar ? Scrollable.maybeOf(context)?.position : null;
  }

  @override
  void dispose() {
    _puntero.dispose();
    super.dispose();
  }

  void _seguir(Offset local, Size tamano) {
    if (!_animar || tamano.isEmpty) return;
    _puntero.value = Offset(
      (local.dx / tamano.width) * 2 - 1,
      (local.dy / tamano.height) * 2 - 1,
    );
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final fondo = scheme.surface;
    final velo = scheme.scrim;
    final foto = Image(
      image: widget.imagen,
      fit: BoxFit.cover,
      width: double.infinity,
      height: double.infinity,
      gaplessPlayback: true,
      excludeFromSemantics: true,
    );
    final position = _position;

    return SizedBox(
      height: widget.alto,
      width: double.infinity,
      child: LayoutBuilder(
        builder: (context, caja) => MouseRegion(
          onHover: (e) => _seguir(e.localPosition, caja.biggest),
          onExit: (_) => _puntero.value = Offset.zero,
          child: ClipRect(
            child: Stack(
              fit: StackFit.expand,
              children: [
                RepaintBoundary(
                  child: ValueListenableBuilder<Offset>(
                    valueListenable: _puntero,
                    child: foto,
                    builder: (context, puntero, foto) =>
                        TweenAnimationBuilder<Offset>(
                          tween: Tween(end: puntero),
                          duration: LavaderoMotion.slow,
                          curve: LavaderoMotion.emphasized,
                          child: foto,
                          builder: (context, p, foto) => position == null
                              ? _transformar(0, p, foto!)
                              : AnimatedBuilder(
                                  animation: position,
                                  child: foto,
                                  builder: (context, foto) => _transformar(
                                    position.hasPixels
                                        ? position.pixels.clamp(
                                            0.0,
                                            widget.alto,
                                          )
                                        : 0.0,
                                    p,
                                    foto!,
                                  ),
                                ),
                        ),
                  ),
                ),
                DecoratedBox(
                  decoration: BoxDecoration(
                    gradient: LinearGradient(
                      begin: Alignment.topCenter,
                      end: Alignment.bottomCenter,
                      // Oscuro hasta [zonaTexto] (el texto blanco siempre
                      // pasa AA, también con el tema claro del lavadero) y
                      // después se funde con el fondo de la página.
                      stops: const [0, 0.4, HeroeFoto.zonaTexto, 1],
                      colors: [
                        velo.withValues(alpha: 0.55),
                        velo.withValues(alpha: 0.3),
                        velo.withValues(alpha: 0.6),
                        fondo,
                      ],
                    ),
                  ),
                ),
                widget.child,
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _transformar(double scroll, Offset puntero, Widget foto) {
    final t = scroll / widget.alto;
    final escala = 1 + LavaderoMotion.heroeZoom * (0.4 + t);
    const d = LavaderoMotion.punteroDesplazamiento;
    return Transform(
      alignment: Alignment.center,
      transform: Matrix4.translationValues(
        -puntero.dx * d,
        scroll * LavaderoMotion.parallaxFactor - puntero.dy * d,
        0,
      )..scaleByDouble(escala, escala, 1, 1),
      child: foto,
    );
  }
}
