import 'package:flutter/material.dart';

import '../vertical/vertical.dart';
import 'design_tokens.dart';

/// Identidad visual de una vertical (spec 019): degradados y colores de marca
/// que el `ColorScheme` no expresa. Va como extensión del tema.
@immutable
class IdentidadVisual extends ThemeExtension<IdentidadVisual> {
  const IdentidadVisual({
    required this.vertical,
    required this.marca,
    required this.marcaFuerte,
    required this.profundo,
    required this.sobreMarca,
    required this.sobreMarcaSuave,
    required this.sobreProfundo,
    required this.sobreProfundoSuave,
    required this.acento,
    required this.exito,
    required this.alerta,
    required this.info,
    required this.exitoContenedor,
    required this.alertaContenedor,
    required this.siempreOscura,
    required this.logoContenedor,
  });

  final Vertical vertical;

  /// Decorativo (sin texto encima).
  final LinearGradient marca;

  /// Lleva texto o ícono encima.
  final LinearGradient marcaFuerte;

  /// Héroes.
  final LinearGradient profundo;

  /// Texto sólido sobre [marcaFuerte] y [profundo].
  final Color sobreMarca;
  final Color sobreMarcaSuave;

  /// Texto e íconos sobre [profundo], su versión suave y el acento resaltado.
  final Color sobreProfundo;
  final Color sobreProfundoSuave;
  final Color acento;
  final Color exito;
  final Color alerta;
  final Color info;

  /// Fondos de `StatusBadge`.
  final Color exitoContenedor;
  final Color alertaContenedor;
  final bool siempreOscura;

  /// Final del degradado del logo sobre fondo oscuro.
  final Color logoContenedor;

  static const LinearGradient _navajaMarca = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [NavajaColors.laton, NavajaColors.latonProfundo],
  );
  static const LinearGradient _navajaCta = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [NavajaColors.ctaInicio, NavajaColors.ctaFin],
  );

  static const LinearGradient _navajaProfundo = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [
      NavajaColors.profundoInicio,
      NavajaColors.profundoMedio,
      NavajaColors.profundoFin,
    ],
  );

  static final IdentidadVisual _barberia = _crear(
    Vertical.barberia,
    Brightness.dark,
  );
  static final IdentidadVisual _lavaderoClaro = _crear(
    Vertical.lavadero,
    Brightness.light,
  );
  static final IdentidadVisual _lavaderoOscuro = _crear(
    Vertical.lavadero,
    Brightness.dark,
  );

  /// Instancias únicas por vertical y brillo (comparables por identidad).
  static IdentidadVisual de(Vertical v, Brightness b) => switch (v) {
    Vertical.barberia => _barberia,
    Vertical.lavadero =>
      b == Brightness.dark ? _lavaderoOscuro : _lavaderoClaro,
  };

  static IdentidadVisual _crear(Vertical v, Brightness b) {
    switch (v) {
      case Vertical.barberia:
        return const IdentidadVisual(
          vertical: Vertical.barberia,
          marca: _navajaMarca,
          marcaFuerte: _navajaCta,
          profundo: _navajaProfundo,
          sobreMarca: NavajaColors.ctaTexto,
          sobreMarcaSuave: NavajaColors.ctaTextoSuave,
          sobreProfundo: NavajaColors.texto,
          sobreProfundoSuave: NavajaColors.textoSecundario,
          acento: NavajaColors.laton,
          exito: NavajaColors.exito,
          alerta: NavajaColors.alerta,
          info: NavajaColors.info,
          exitoContenedor: NavajaColors.exitoContenedor,
          alertaContenedor: NavajaColors.alertaContenedor,
          siempreOscura: true,
          logoContenedor: NavajaColors.latonContenedor,
        );
      case Vertical.lavadero:
        final oscuro = b == Brightness.dark;
        final alfa = oscuro ? 0.20 : 0.12;
        return IdentidadVisual(
          vertical: Vertical.lavadero,
          marca: LavaderoGradients.brand,
          marcaFuerte: LavaderoGradients.brandStrong,
          profundo: LavaderoGradients.deep,
          sobreMarca: LavaderoColors.white,
          sobreMarcaSuave: LavaderoColors.onBrandMuted,
          sobreProfundo: LavaderoColors.white,
          sobreProfundoSuave: LavaderoColors.onBrandMuted,
          acento: LavaderoColors.aquaBright,
          exito: LavaderoColors.success,
          alerta: LavaderoColors.warning,
          info: LavaderoColors.info,
          exitoContenedor: LavaderoColors.success.withValues(alpha: alfa),
          alertaContenedor: LavaderoColors.warning.withValues(alpha: alfa),
          siempreOscura: false,
          logoContenedor: LavaderoColors.aquaContainer,
        );
    }
  }

  /// Color sólido de marca (brillos, sombras): inicio de [marcaFuerte].
  Color get colorMarca => marcaFuerte.colors.first;

  /// Color de acento secundario: final de [marca].
  Color get colorAcento => marca.colors.last;

  /// Sin extensión en el tema (pruebas sueltas): identidad de lavadero.
  static IdentidadVisual of(BuildContext context) {
    final tema = Theme.of(context);
    return tema.extension<IdentidadVisual>() ??
        IdentidadVisual.de(Vertical.lavadero, tema.brightness);
  }

  @override
  IdentidadVisual copyWith({
    Vertical? vertical,
    LinearGradient? marca,
    LinearGradient? marcaFuerte,
    LinearGradient? profundo,
    Color? sobreMarca,
    Color? sobreMarcaSuave,
    Color? sobreProfundo,
    Color? sobreProfundoSuave,
    Color? acento,
    Color? exito,
    Color? alerta,
    Color? info,
    Color? exitoContenedor,
    Color? alertaContenedor,
    bool? siempreOscura,
    Color? logoContenedor,
  }) => IdentidadVisual(
    vertical: vertical ?? this.vertical,
    marca: marca ?? this.marca,
    marcaFuerte: marcaFuerte ?? this.marcaFuerte,
    profundo: profundo ?? this.profundo,
    sobreMarca: sobreMarca ?? this.sobreMarca,
    sobreMarcaSuave: sobreMarcaSuave ?? this.sobreMarcaSuave,
    sobreProfundo: sobreProfundo ?? this.sobreProfundo,
    sobreProfundoSuave: sobreProfundoSuave ?? this.sobreProfundoSuave,
    acento: acento ?? this.acento,
    exito: exito ?? this.exito,
    alerta: alerta ?? this.alerta,
    info: info ?? this.info,
    exitoContenedor: exitoContenedor ?? this.exitoContenedor,
    alertaContenedor: alertaContenedor ?? this.alertaContenedor,
    siempreOscura: siempreOscura ?? this.siempreOscura,
    logoContenedor: logoContenedor ?? this.logoContenedor,
  );

  @override
  IdentidadVisual lerp(ThemeExtension<IdentidadVisual>? other, double t) =>
      other is IdentidadVisual && t >= 0.5 ? other : this;
}
