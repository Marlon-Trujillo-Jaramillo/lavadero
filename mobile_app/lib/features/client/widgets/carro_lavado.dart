import 'dart:math' as math;

import 'package:flutter/widgets.dart';
import 'package:lavadero_core/lavadero_core.dart';

/// Cuánto de cada cosa tiene el carro en un punto del lavado (spec 028, app).
/// Función pura del progreso: sucio → espuma → agua → brillo.
@immutable
class EstadoLavado {
  const EstadoLavado._(this.sucio, this.espuma, this.mojado, this.brillo);

  final double sucio;
  final double espuma;
  final double mojado;
  final double brillo;

  static double _tramo(double q, double a, double b) =>
      ((q - a) / (b - a)).clamp(0.0, 1.0);

  factory EstadoLavado.de(double progreso) {
    final q = progreso.clamp(0.0, 1.0);
    final enjabonado = _tramo(q, 0.05, 0.15);
    final enjuagado = _tramo(q, 0.3, 0.4);
    final seco = _tramo(q, 0.6, 0.75);
    return EstadoLavado._(
      1 - enjabonado,
      enjabonado * (1 - enjuagado),
      enjuagado * (1 - seco),
      _tramo(q, 0.75, 0.95),
    );
  }
}

/// El carro de perfil de la escena del túnel, dibujado a tinta, en el estado
/// del lavado que marca [progreso] (0 sucio, 1 limpio y brillante). No se
/// mueve solo: cambia cuando cambia el dato. Decorativo para lectores de
/// pantalla.
class CarroLavado extends StatelessWidget {
  const CarroLavado({super.key, required this.progreso});

  final double progreso;

  @override
  Widget build(BuildContext context) => ExcludeSemantics(
    child: RepaintBoundary(
      child: CustomPaint(
        painter: _PintorCarro(
          EstadoLavado.de(progreso),
          IdentidadVisual.of(context),
        ),
        size: Size.infinite,
      ),
    ),
  );
}

class _PintorCarro extends CustomPainter {
  _PintorCarro(this.estado, this.identidad);

  final EstadoLavado estado;

  /// Colores de la vertical: el carro va sobre el degradado profundo del héroe.
  final IdentidadVisual identidad;

  /// Espacio de diseño: el mismo de la escena web (cola en x = 0, piso en y = 0).
  static const _largo = 520.0;
  static const _alto = 190.0;
  static const _ruedas = [110.0, 410.0];

  /// Hueco del guardabarros alrededor de la rueda en [x].
  static Rect _rueda(double x) =>
      Rect.fromCircle(center: Offset(x, -44), radius: 54);

  static Path _carroceria() {
    final arco = math.asin(14 / 54);
    return Path()
      ..moveTo(30, -30)
      ..lineTo(30, -82)
      ..quadraticBezierTo(32, -106, 64, -110)
      ..lineTo(150, -114)
      ..cubicTo(175, -118, 195, -160, 222, -174)
      ..quadraticBezierTo(232, -180, 250, -180)
      ..lineTo(318, -180)
      ..quadraticBezierTo(336, -180, 348, -170)
      ..cubicTo(370, -150, 392, -126, 410, -120)
      ..lineTo(480, -112)
      ..quadraticBezierTo(504, -108, 510, -90)
      ..lineTo(512, -52)
      ..quadraticBezierTo(512, -32, 496, -30)
      ..lineTo(464, -30)
      ..arcTo(_rueda(_ruedas[1]), arco, -(math.pi + 2 * arco), false)
      ..lineTo(164, -30)
      ..arcTo(_rueda(_ruedas[0]), arco, -(math.pi + 2 * arco), false)
      ..close();
  }

  static Path _ventanas() => Path()
    ..moveTo(162, -118)
    ..cubicTo(184, -122, 202, -158, 228, -170)
    ..quadraticBezierTo(238, -174, 254, -174)
    ..lineTo(316, -174)
    ..quadraticBezierTo(332, -174, 342, -165)
    ..cubicTo(360, -148, 378, -130, 394, -122)
    ..close();

  /// Las siluetas no cambian: se calculan una vez.
  static final Path _cuerpo = _carroceria();
  static final Path _vidrios = _ventanas();

  /// Puntos fijos (siempre los mismos) para la mugre, la espuma y las gotas.
  static final List<Offset> _manchas = [
    for (var i = 0; i < 26; i++)
      Offset(48 + (i * 173) % 450, -40 - ((i * 37) % 64).toDouble()),
  ];

  @override
  void paint(Canvas canvas, Size size) {
    final s = math.min(size.width / _largo, size.height / _alto);
    canvas
      ..save()
      ..translate(
        (size.width - _largo * s) / 2,
        size.height - (size.height - _alto * s) / 2,
      )
      ..scale(s);

    final cuerpo = _cuerpo;
    final ventanas = _vidrios;
    final tinta = Paint()
      ..color = identidad.profundo.colors.first
      ..style = PaintingStyle.stroke
      ..strokeWidth = 5
      ..strokeJoin = StrokeJoin.round;

    canvas
      ..drawPath(
        cuerpo,
        Paint()
          ..shader = LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [identidad.sobreProfundo, identidad.sobreProfundoSuave],
          ).createShader(const Rect.fromLTWH(0, -180, _largo, 150)),
      )
      ..drawPath(ventanas, Paint()..color = identidad.profundo.colors.first)
      ..save()
      ..clipPath(cuerpo);

    final e = estado;
    if (e.sucio > 0) {
      final mugre = Paint()
        ..color = identidad.alerta.withValues(alpha: 0.45 * e.sucio);
      for (final m in _manchas) {
        canvas.drawOval(
          Rect.fromCenter(center: m, width: 30, height: 16),
          mugre,
        );
      }
    }
    if (e.brillo > 0) {
      canvas.drawRect(
        const Rect.fromLTWH(40, -104, 460, 4),
        Paint()..color = identidad.acento.withValues(alpha: 0.7 * e.brillo),
      );
    }
    canvas
      ..restore()
      ..drawPath(cuerpo, tinta)
      ..drawPath(ventanas, tinta..strokeWidth = 3);
    if (e.brillo > 0) {
      // Destello sobre el vidrio: el reflejo de la luz del túnel.
      canvas.drawOval(
        Rect.fromCenter(center: const Offset(300, -160), width: 70, height: 8),
        Paint()
          ..color = identidad.sobreProfundo.withValues(alpha: 0.6 * e.brillo),
      );
    }

    if (e.mojado > 0) {
      final gota = Paint()
        ..color = identidad.acento.withValues(alpha: 0.8 * e.mojado);
      for (final m in _manchas) {
        canvas.drawOval(Rect.fromCenter(center: m, width: 6, height: 9), gota);
      }
    }
    if (e.espuma > 0) {
      final espuma = Paint()
        ..color = identidad.sobreProfundo.withValues(alpha: 0.95 * e.espuma);
      final borde = Paint()
        ..color = identidad.acento.withValues(alpha: 0.9 * e.espuma)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 3;
      final grumos = Path();
      for (var x = 40.0; x < 505; x += 14) {
        grumos.addOval(
          Rect.fromCircle(
            center: Offset(x, _techo(x) - 2),
            radius: 10 + (x * 7) % 8,
          ),
        );
      }
      for (final m in _manchas.take(12)) {
        grumos.addOval(Rect.fromCircle(center: m, radius: 9));
      }
      canvas
        ..drawPath(grumos, borde)
        ..drawPath(grumos, espuma);
    }

    final llanta = Paint()..color = identidad.profundo.colors.first;
    final rin = Paint()..color = identidad.sobreProfundoSuave;
    for (final x in _ruedas) {
      canvas
        ..drawCircle(Offset(x, -44), 44, llanta)
        ..drawCircle(Offset(x, -44), 24, rin)
        ..drawCircle(Offset(x, -44), 7, llanta);
    }
    canvas.restore();
  }

  /// Perfil superior del carro (el mismo de la escena web).
  static double _techo(double x) {
    const puntos = [
      (30.0, -82.0),
      (64.0, -110.0),
      (150.0, -114.0),
      (222.0, -174.0),
      (250.0, -180.0),
      (318.0, -180.0),
      (348.0, -170.0),
      (410.0, -120.0),
      (480.0, -112.0),
      (510.0, -90.0),
    ];
    for (var i = 1; i < puntos.length; i++) {
      final (x1, y1) = puntos[i];
      if (x <= x1) {
        final (x0, y0) = puntos[i - 1];
        return y0 + (y1 - y0) * (x - x0) / (x1 - x0);
      }
    }
    return puntos.last.$2;
  }

  @override
  bool shouldRepaint(_PintorCarro old) =>
      !identical(old.identidad, identidad) ||
      old.estado.sucio != estado.sucio ||
      old.estado.espuma != estado.espuma ||
      old.estado.mojado != estado.mojado ||
      old.estado.brillo != estado.brillo;
}
