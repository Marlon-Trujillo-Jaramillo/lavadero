import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';

/// Cabecera fija de un `CustomScrollView`: el título grande (`headlineLarge`)
/// se encoge y sube hasta quedar como `titleLarge` en la barra al colapsar. El
/// título se mueve con `Transform` (escala y traslación), no cambiando su
/// estilo; el [fondo] opcional se desplaza más lento y se desvanece. El
/// [subtitulo] va sobre el título y se desvanece al empezar a colapsar.
class CabeceraColapsable extends StatelessWidget {
  const CabeceraColapsable({
    super.key,
    required this.titulo,
    this.subtitulo,
    this.fondo,
    this.altoExpandido = 220,
  });

  /// Clave de la transformación de escala del título (para pruebas).
  static const claveTitulo = ValueKey('cabecera-colapsable-titulo');

  final String titulo;
  final Widget? subtitulo;
  final Widget? fondo;
  final double altoExpandido;

  @override
  Widget build(BuildContext context) {
    final minimo = MediaQuery.paddingOf(context).top + kToolbarHeight;
    return SliverPersistentHeader(
      pinned: true,
      delegate: _Delegate(
        titulo: titulo,
        subtitulo: subtitulo,
        fondo: fondo,
        minimo: minimo,
        maximo: altoExpandido < minimo ? minimo : altoExpandido,
        reducido: MediaQuery.disableAnimationsOf(context),
      ),
    );
  }
}

class _Delegate extends SliverPersistentHeaderDelegate {
  _Delegate({
    required this.titulo,
    required this.subtitulo,
    required this.fondo,
    required this.minimo,
    required this.maximo,
    required this.reducido,
  });

  final String titulo;
  final Widget? subtitulo;
  final Widget? fondo;
  final double minimo;
  final double maximo;
  final bool reducido;

  @override
  double get minExtent => minimo;
  @override
  double get maxExtent => maximo;

  @override
  bool shouldRebuild(_Delegate old) =>
      titulo != old.titulo ||
      subtitulo != old.subtitulo ||
      fondo != old.fondo ||
      minimo != old.minimo ||
      maximo != old.maximo ||
      reducido != old.reducido;

  @override
  Widget build(BuildContext context, double shrinkOffset, bool overlaps) {
    final textos = Theme.of(context).textTheme;
    final grande = textos.headlineLarge!;
    final chico = textos.titleLarge!;
    final rango = maximo - minimo;
    final desplazado = shrinkOffset.clamp(0.0, rango);
    final t = rango == 0 ? 1.0 : desplazado / rango;
    final escala = 1 - t * (1 - (chico.fontSize! / grande.fontSize!));
    // La caja del contenido mide siempre `maximo`; la parte que sobra se recorta.
    Widget fija(Widget hijo) => OverflowBox(
      alignment: Alignment.topLeft,
      minHeight: maximo,
      maxHeight: maximo,
      child: SizedBox(height: maximo, child: hijo),
    );

    final fondoWidget = fondo;
    return ClipRect(
      child: Stack(
        fit: StackFit.expand,
        children: [
          // Fondo opaco: anclada, el contenido que pasa debajo no se ve.
          ColoredBox(color: Theme.of(context).colorScheme.surface),
          if (fondoWidget != null)
            Positioned.fill(
              child: RepaintBoundary(
                child: Opacity(
                  opacity: reducido
                      ? 1 - t
                      : 1 - LavaderoMotion.emphasized.transform(t),
                  child: Transform.translate(
                    offset: Offset(
                      0,
                      reducido
                          ? 0
                          : -desplazado * LavaderoMotion.parallaxFactor,
                    ),
                    child: fija(fondoWidget),
                  ),
                ),
              ),
            ),
          fija(
            Transform.translate(
              offset: Offset(0, -desplazado),
              child: Padding(
                padding: const EdgeInsets.only(
                  left: LavaderoSpacing.lg,
                  right: LavaderoSpacing.lg,
                  bottom: LavaderoSpacing.smd,
                ),
                child: Align(
                  alignment: Alignment.bottomLeft,
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      if (subtitulo != null)
                        Opacity(
                          opacity: (1 - t * 2).clamp(0.0, 1.0),
                          child: subtitulo,
                        ),
                      Transform.scale(
                        key: CabeceraColapsable.claveTitulo,
                        alignment: Alignment.bottomLeft,
                        scale: escala,
                        child: Text(
                          titulo,
                          style: grande,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
