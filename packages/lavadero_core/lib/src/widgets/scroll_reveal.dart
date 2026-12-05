import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';

/// Mide dónde está un widget respecto al viewport del [Scrollable] que lo
/// contiene, sin reconstruir nada: la posición del elemento en el contenido se
/// toma una vez (tras el layout) y después solo se resta el scroll. Así el
/// valor es correcto aunque el layout del cuadro actual aún no se haya hecho.
/// Uso interno de las piezas de movimiento (no se exporta).
class MedidorViewport {
  MedidorViewport(this._context);

  final BuildContext _context;
  ScrollPosition? _position;
  double _tope = 0;
  double _alto = 0;

  /// Mide una vez. `false` si no hay [Scrollable] o aún no hay layout.
  bool medir() {
    final scrollable = Scrollable.maybeOf(_context);
    final box = _context.findRenderObject();
    final viewport = scrollable?.context.findRenderObject();
    if (scrollable == null ||
        box is! RenderBox ||
        viewport is! RenderBox ||
        !box.attached ||
        !box.hasSize ||
        !viewport.hasSize ||
        !scrollable.position.hasPixels) {
      return false;
    }
    _position = scrollable.position;
    _tope =
        box.localToGlobal(Offset.zero, ancestor: viewport).dy +
        _position!.pixels;
    _alto = box.size.height;
    return true;
  }

  /// Cuánto ha entrado por el borde inferior, de 0 a 1, en una franja de
  /// [franja] píxeles (tope: un cuarto del viewport).
  double entrada() {
    final p = _position!;
    final viewportAlto = p.viewportDimension;
    final banda = _alto.clamp(1.0, viewportAlto * 0.25);
    final arriba = _tope - p.pixels;
    return ((viewportAlto - arriba) / banda).clamp(0.0, 1.0);
  }

  /// Hay al menos un píxel dentro del viewport.
  bool get visible {
    final p = _position!;
    final arriba = _tope - p.pixels;
    return arriba < p.viewportDimension && arriba + _alto > 0;
  }

  void escuchar(VoidCallback f) => _position?.addListener(f);
  void dejarDeEscuchar(VoidCallback f) => _position?.removeListener(f);
}

/// Revela su hijo al entrar en el viewport: opacidad, desplazamiento corto y
/// escala 0.96 a 1 según cuánto ha entrado, con la curva `emphasized`. Una vez
/// revelado se queda revelado (sin parpadeo al volver a subir). Los elementos
/// que ya están a la vista en el primer cuadro entran de golpe, escalonados
/// por [index] como [FadeSlideIn], en menos de `revealDuracion`.
///
/// Solo anima transformación y opacidad; el hijo no se reconstruye al hacer
/// scroll. Pensado para listas verticales.
class ScrollReveal extends StatefulWidget {
  const ScrollReveal({super.key, required this.child, this.index = 0});

  final Widget child;
  final int index;

  @override
  State<ScrollReveal> createState() => _ScrollRevealState();
}

class _ScrollRevealState extends State<ScrollReveal>
    with SingleTickerProviderStateMixin {
  static const _maxEscalonados = 3;

  // Progreso ya con curva, 0 a 1. Solo crece.
  final ValueNotifier<double> _progreso = ValueNotifier(0);
  late final MedidorViewport _medidor = MedidorViewport(context);
  AnimationController? _entrada;
  bool _escuchando = false;
  bool _iniciado = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_iniciado) return;
    _iniciado = true;
    if (MediaQuery.disableAnimationsOf(context)) return;
    WidgetsBinding.instance.addPostFrameCallback((_) => _arrancar());
  }

  void _arrancar() {
    if (!mounted) return;
    if (!_medidor.medir()) {
      _animarEntrada(); // sin scroll alrededor: entra como FadeSlideIn
      return;
    }
    if (_medidor.entrada() >= 1) {
      _animarEntrada(); // ya a la vista en el primer cuadro
      return;
    }
    _medidor.escuchar(_alHacerScroll);
    _escuchando = true;
    _alHacerScroll();
  }

  void _alHacerScroll() {
    final v = LavaderoMotion.emphasized.transform(_medidor.entrada());
    if (v > _progreso.value) _progreso.value = v;
    if (_progreso.value >= 1) _dejarDeEscuchar();
  }

  void _animarEntrada() {
    final c = AnimationController(
      vsync: this,
      duration: LavaderoMotion.revealDuracion,
    );
    final retraso =
        LavaderoMotion.stagger * widget.index.clamp(0, _maxEscalonados);
    final curva = CurvedAnimation(
      parent: c,
      curve: Interval(
        retraso.inMicroseconds / LavaderoMotion.revealDuracion.inMicroseconds,
        1,
        curve: LavaderoMotion.emphasized,
      ),
    );
    c.addListener(() => _progreso.value = curva.value);
    _entrada = c..forward();
  }

  void _dejarDeEscuchar() {
    if (!_escuchando) return;
    _escuchando = false;
    _medidor.dejarDeEscuchar(_alHacerScroll);
  }

  @override
  void dispose() {
    _dejarDeEscuchar();
    _entrada?.dispose();
    _progreso.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (MediaQuery.disableAnimationsOf(context)) return widget.child;
    return AnimatedBuilder(
      animation: _progreso,
      // El hijo se construye una vez; solo se mueve la capa.
      child: RepaintBoundary(child: widget.child),
      builder: (context, child) {
        final p = _progreso.value;
        return Opacity(
          opacity: p,
          child: Transform.translate(
            offset: Offset(0, LavaderoMotion.revealDistancia * (1 - p)),
            child: Transform.scale(scale: 0.96 + 0.04 * p, child: child),
          ),
        );
      },
    );
  }
}
