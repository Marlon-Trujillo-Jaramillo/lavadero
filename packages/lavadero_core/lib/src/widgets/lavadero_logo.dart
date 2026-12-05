import 'package:flutter/material.dart';

import '../theme/identidad_visual.dart';
import '../vertical/terminos.dart';
import '../vertical/vertical.dart';

/// Marca de Lavadero: una gota con degradado océano→turquesa y un brillo,
/// dibujada en código (nítida a cualquier tamaño, sin assets). Con
/// [showWordmark] agrega el nombre al lado.
class LavaderoLogo extends StatelessWidget {
  const LavaderoLogo({
    super.key,
    this.size = 36,
    this.showWordmark = false,
    this.onDark = false,
    this.label,
    this.terminos,
  });

  final double size;
  final bool showWordmark;

  /// Sobre fondos de marca/oscuros: wordmark en blanco.
  final bool onDark;

  /// Sin valor: el nombre de la app según la vertical de compilación.
  final String? label;

  /// Sin valor: los de la vertical del tema.
  final Terminos? terminos;

  @override
  Widget build(BuildContext context) {
    final identidad = IdentidadVisual.of(context);
    final t = terminos ?? Terminos.de(identidad.vertical);
    final gota = t.vertical == Vertical.lavadero;
    final mark = SizedBox.square(
      dimension: size,
      child: CustomPaint(
        painter: _DropPainter(identidad: identidad, onDark: onDark, gota: gota),
        child: gota
            ? null
            : Center(
                child: Icon(
                  t.iconoMarca,
                  size: size * 0.56,
                  color: identidad.sobreMarca,
                ),
              ),
      ),
    );
    if (!showWordmark) return mark;
    final textTheme = Theme.of(context).textTheme;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        mark,
        SizedBox(width: size * 0.3),
        Flexible(
          child: Text(
            label ?? t.nombreApp,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: textTheme.titleLarge?.copyWith(
              fontSize: size * 0.62,
              fontWeight: FontWeight.w800,
              letterSpacing: -0.6,
              color: onDark ? identidad.sobreProfundo : null,
            ),
          ),
        ),
      ],
    );
  }
}

class _DropPainter extends CustomPainter {
  const _DropPainter({
    required this.identidad,
    required this.onDark,
    required this.gota,
  });

  final IdentidadVisual identidad;
  final bool onDark;
  final bool gota;

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width;
    final h = size.height;
    final rect = Offset.zero & size;

    // Contenedor redondeado (squircle) con degradado de marca.
    final container = RRect.fromRectAndRadius(rect, Radius.circular(w * 0.3));
    final claro = onDark && gota;
    final containerPaint = Paint()
      ..shader =
          (claro
                  ? LinearGradient(
                      colors: [identidad.sobreMarca, identidad.sobreMarcaSuave],
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                    )
                  : identidad.marca)
              .createShader(rect);
    canvas.drawRRect(container, containerPaint);
    if (!gota) return;

    // Gota.
    final drop = Path()
      ..moveTo(w * 0.5, h * 0.18)
      ..cubicTo(w * 0.5, h * 0.18, w * 0.27, h * 0.46, w * 0.27, h * 0.6)
      ..cubicTo(w * 0.27, h * 0.73, w * 0.37, h * 0.83, w * 0.5, h * 0.83)
      ..cubicTo(w * 0.63, h * 0.83, w * 0.73, h * 0.73, w * 0.73, h * 0.6)
      ..cubicTo(w * 0.73, h * 0.46, w * 0.5, h * 0.18, w * 0.5, h * 0.18)
      ..close();
    canvas.drawPath(
      drop,
      Paint()..color = onDark ? identidad.colorMarca : identidad.sobreMarca,
    );

    // Brillo.
    final shine = Path()
      ..addArc(
        Rect.fromCircle(center: Offset(w * 0.5, h * 0.6), radius: w * 0.14),
        2.4,
        1.1,
      );
    canvas.drawPath(
      shine,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeCap = StrokeCap.round
        ..strokeWidth = w * 0.045
        ..color = (onDark ? identidad.sobreMarca : identidad.colorAcento)
            .withValues(alpha: 0.9),
    );
  }

  @override
  bool shouldRepaint(_DropPainter oldDelegate) =>
      oldDelegate.onDark != onDark ||
      oldDelegate.gota != gota ||
      oldDelegate.identidad != identidad;
}
