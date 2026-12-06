import 'dart:ui' show PointerDeviceKind;

import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';

/// Carrusel horizontal con imán (spec 023): se desliza con el dedo, el mouse o
/// el trackpad, se detiene siempre en una tarjeta, y la del centro crece
/// mientras las de los lados se encogen y atenúan. En pantallas anchas se ven
/// más tarjetas a la vez.
class CarruselIman extends StatefulWidget {
  const CarruselIman({
    super.key,
    required this.itemCount,
    required this.itemBuilder,
    this.alto = LavaderoSizes.carruselAlto,
  });

  final int itemCount;
  final IndexedWidgetBuilder itemBuilder;
  final double alto;

  @override
  State<CarruselIman> createState() => _CarruselImanState();
}

class _CarruselImanState extends State<CarruselIman> {
  PageController? _controller;
  double? _fraccion;

  @override
  void dispose() {
    _controller?.dispose();
    super.dispose();
  }

  PageController _controllerPara(double fraccion) {
    if (_controller == null || _fraccion != fraccion) {
      final pagina = _controller?.hasClients == true
          ? _controller!.page?.round() ?? 0
          : 0;
      // El PageView todavía está pegado al anterior en este cuadro: se suelta
      // después, nunca mientras alguien lo escucha.
      final anterior = _controller;
      if (anterior != null) {
        WidgetsBinding.instance.addPostFrameCallback((_) => anterior.dispose());
      }
      _controller = PageController(
        viewportFraction: fraccion,
        initialPage: pagina,
      );
      _fraccion = fraccion;
    }
    return _controller!;
  }

  @override
  Widget build(BuildContext context) {
    final animar = !MediaQuery.disableAnimationsOf(context);
    return SizedBox(
      height: widget.alto,
      child: LayoutBuilder(
        builder: (context, caja) {
          final controller = _controllerPara(
            caja.maxWidth >= LavaderoBreakpoints.compact
                ? LavaderoSizes.carruselFraccionAncha
                : LavaderoSizes.carruselFraccion,
          );
          return ScrollConfiguration(
            behavior: ScrollConfiguration.of(context).copyWith(
              dragDevices: {
                PointerDeviceKind.touch,
                PointerDeviceKind.mouse,
                PointerDeviceKind.trackpad,
                PointerDeviceKind.stylus,
              },
            ),
            child: PageView.builder(
              controller: controller,
              padEnds: false,
              itemCount: widget.itemCount,
              itemBuilder: (context, i) {
                final hijo = Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: LavaderoSpacing.sm,
                  ),
                  child: widget.itemBuilder(context, i),
                );
                if (!animar) return hijo;
                return AnimatedBuilder(
                  animation: controller,
                  child: RepaintBoundary(child: hijo),
                  builder: (context, child) {
                    final pagina =
                        controller.hasClients &&
                            controller.position.haveDimensions
                        ? controller.page ?? 0
                        : 0.0;
                    final d = (pagina - i).abs().clamp(0.0, 1.0);
                    return Opacity(
                      opacity: 1 - LavaderoMotion.carruselOpacidadLateral * d,
                      child: Transform.scale(
                        scale: 1 - LavaderoMotion.carruselEscalaLateral * d,
                        child: child,
                      ),
                    );
                  },
                );
              },
            ),
          );
        },
      ),
    );
  }
}
