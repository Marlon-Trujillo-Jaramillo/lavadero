import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import '../theme/identidad_visual.dart';

/// Un cuadro de [SliverEscenaScroll]: foto, título y una línea de texto.
class EscenaCuadro {
  const EscenaCuadro({
    required this.imagen,
    required this.titulo,
    required this.texto,
  });

  final ImageProvider imagen;
  final String titulo;
  final String texto;
}

/// Escena que avanza con el scroll, "como un video" (spec 023). Ocupa varias
/// pantallas de recorrido; mientras se baja, un cuadro del alto del viewport
/// queda fijo y las fotos se funden una en otra con un zoom lento, cada una
/// con su título. Lo marca el scroll, no un reloj: al subir, retrocede.
///
/// Es un sliver para conocer su desplazamiento exacto en cada layout
/// (`SliverConstraints.scrollOffset`), sin el cuadro de retraso que daría
/// medir con `localToGlobal`. Con animaciones reducidas se ve como una lista
/// de fotos fijas con su texto.
class SliverEscenaScroll extends StatefulWidget {
  const SliverEscenaScroll({super.key, required this.cuadros});

  final List<EscenaCuadro> cuadros;

  @override
  State<SliverEscenaScroll> createState() => _SliverEscenaScrollState();
}

class _SliverEscenaScrollState extends State<SliverEscenaScroll> {
  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    // Decodifica antes de que el usuario llegue: el fundido no espera a la red
    // ni al decodificador.
    for (final c in widget.cuadros) {
      precacheImage(c.imagen, context);
    }
  }

  @override
  Widget build(BuildContext context) {
    final cuadros = widget.cuadros;
    if (cuadros.isEmpty) return const SliverToBoxAdapter();
    if (MediaQuery.disableAnimationsOf(context)) {
      return SliverList.list(
        children: [
          for (var i = 0; i < cuadros.length; i++)
            SizedBox(
              height: LavaderoSizes.carruselAlto,
              child: _Cuadro(cuadros: cuadros, avance: i.toDouble()),
            ),
        ],
      );
    }
    return SliverLayoutBuilder(
      builder: (context, constraints) {
        final alto = constraints.viewportMainAxisExtent;
        final recorrido =
            alto * LavaderoMotion.escenaPantallasPorFoto * (cuadros.length - 1);
        final fijo = constraints.scrollOffset.clamp(0.0, recorrido);
        final avance = recorrido == 0
            ? 0.0
            : fijo / recorrido * (cuadros.length - 1);
        return SliverToBoxAdapter(
          child: SizedBox(
            height: alto + recorrido,
            child: Stack(
              children: [
                Positioned(
                  top: fijo,
                  left: 0,
                  right: 0,
                  height: alto,
                  child: RepaintBoundary(
                    child: _Cuadro(cuadros: cuadros, avance: avance),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}

/// La foto se sostiene entera durante la mitad de su tramo y se funde con la
/// vecina en la otra mitad ([d] = distancia al centro de su tramo).
double _fotoVisible(double d) => (1.5 - 2 * d.abs()).clamp(0.0, 1.0);

/// El texto se queda quieto y legible en el centro del tramo y se va antes de
/// que llegue el siguiente (nunca se cruzan dos).
double _textoVisible(double d) => ((0.45 - d.abs()) / 0.2).clamp(0.0, 1.0);

/// El cuadro fijo. [avance] va de 0 a `cuadros.length - 1`: la parte entera
/// es la foto actual y la decimal, cuánto falta para la siguiente.
class _Cuadro extends StatelessWidget {
  const _Cuadro({required this.cuadros, required this.avance});

  final List<EscenaCuadro> cuadros;
  final double avance;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final fondo = theme.colorScheme.surface;
    final velo = theme.colorScheme.scrim;
    final n = cuadros.length;
    return ColoredBox(
      color: velo,
      child: Stack(
        fit: StackFit.expand,
        children: [
          for (var i = 0; i < n; i++)
            if ((avance - i).abs() < 1)
              Transform.scale(
                // Cada foto se aleja despacio durante su tramo.
                scale:
                    1 +
                    LavaderoMotion.escenaZoom *
                        (1 - ((avance - i + 1) / 2).clamp(0.0, 1.0)),
                child: Image(
                  image: cuadros[i].imagen,
                  fit: BoxFit.cover,
                  gaplessPlayback: true,
                  excludeFromSemantics: true,
                  // Opacidad en la pintura de la imagen: sin `saveLayer`.
                  opacity: AlwaysStoppedAnimation(_fotoVisible(avance - i)),
                ),
              ),
          DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                stops: const [0, 0.25, 0.6, 1],
                colors: [
                  fondo,
                  velo.withValues(alpha: 0.1),
                  velo.withValues(alpha: 0.35),
                  velo.withValues(alpha: 0.9),
                ],
              ),
            ),
          ),
          Positioned(
            left: LavaderoSpacing.lg,
            right: LavaderoSpacing.lg,
            bottom: LavaderoSpacing.xxl,
            child: Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(
                  maxWidth: LavaderoSizes.contentMaxWidth,
                ),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Stack(
                      children: [
                        for (var i = 0; i < n; i++)
                          if ((avance - i).abs() < 0.5)
                            _Texto(
                              cuadro: cuadros[i],
                              numero: i + 1,
                              total: n,
                              visibilidad: _textoVisible(avance - i),
                              desplazamiento: (avance - i),
                            ),
                      ],
                    ),
                    _Progreso(n: n, avance: avance),
                  ],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _Texto extends StatelessWidget {
  const _Texto({
    required this.cuadro,
    required this.numero,
    required this.total,
    required this.visibilidad,
    required this.desplazamiento,
  });

  final EscenaCuadro cuadro;
  final int numero;
  final int total;
  final double visibilidad;
  final double desplazamiento;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final blanco = IdentidadVisual.of(context).sobreProfundo;
    return Opacity(
      opacity: visibilidad,
      child: Transform.translate(
        offset: Offset(0, -desplazamiento * LavaderoSpacing.xxl),
        child: Padding(
          padding: const EdgeInsets.only(bottom: LavaderoSpacing.lg),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                '${numero.toString().padLeft(2, '0')} / '
                '${total.toString().padLeft(2, '0')}',
                style: theme.textTheme.labelLarge?.copyWith(
                  color: theme.colorScheme.primary,
                  fontFeatures: LavaderoTypography.tabular,
                ),
              ),
              const SizedBox(height: LavaderoSpacing.sm),
              Text(
                cuadro.titulo,
                style: theme.textTheme.displayMedium?.copyWith(color: blanco),
              ),
              const SizedBox(height: LavaderoSpacing.sm),
              Text(
                cuadro.texto,
                style: theme.textTheme.titleMedium?.copyWith(
                  color: blanco.withValues(alpha: 0.85),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Una barra por foto que se llena mientras dura su tramo.
class _Progreso extends StatelessWidget {
  const _Progreso({required this.n, required this.avance});

  final int n;
  final double avance;

  @override
  Widget build(BuildContext context) {
    final acento = Theme.of(context).colorScheme.primary;
    final pista = IdentidadVisual.of(context).sobreProfundo;
    return Row(
      children: [
        for (var i = 0; i < n; i++) ...[
          if (i > 0) const SizedBox(width: LavaderoSpacing.xs),
          Expanded(
            child: ClipRRect(
              borderRadius: BorderRadius.circular(LavaderoRadii.full),
              child: SizedBox(
                height: LavaderoSizes.barraProgreso,
                child: ColoredBox(
                  color: pista.withValues(alpha: 0.2),
                  child: FractionallySizedBox(
                    alignment: Alignment.centerLeft,
                    widthFactor: (avance + 1 - i).clamp(0.0, 1.0),
                    child: ColoredBox(color: acento),
                  ),
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}
