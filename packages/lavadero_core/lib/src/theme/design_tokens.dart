import 'package:flutter/material.dart';

/// Identidad "Agua fresca" compartida entre `mobile_app` y `admin_web`:
/// azul petróleo profundo + cian agua sobre papel cálido y aireado (o
/// petróleo-grafito en oscuro). Transmite limpieza y confianza, sin el
/// azul-violeta genérico. Es el ÚNICO archivo del proyecto
/// donde se permite `Color(0x...)`; las pantallas leen el `ColorScheme` del
/// tema o estos tokens con nombre.
abstract final class LavaderoColors {
  // ── Marca ──────────────────────────────────────────────────────────────
  static const Color ocean = Color(0xFF0C6E82);
  static const Color oceanBright = Color(0xFF39A7BA);
  static const Color oceanDeep = Color(0xFF063B47);
  static const Color aqua = Color(0xFF17B6C6);
  static const Color aquaBright = Color(0xFF5FE3EE);

  /// Aqua oscurecido para el extremo de los degradados que llevan texto o
  /// íconos blancos encima: 6:1 contra blanco (el `aqua` de marca da ~2:1 y
  /// no pasa WCAG AA).
  static const Color aquaDeep = Color(0xFF0A6276);

  /// Texto secundario SÓLIDO sobre los degradados de marca (en vez de blanco
  /// translúcido, que sobre `ocean` cae por debajo de 4.5:1): ≥4.6:1 en todo
  /// el recorrido de [LavaderoGradients.deep]/[LavaderoGradients.brandStrong].
  static const Color onBrandMuted = Color(0xFFEAF4F0);

  /// Alias históricos (usados por pantallas existentes).
  static const Color primary = ocean;
  static const Color primaryDark = oceanBright;
  static const Color secondary = aqua;

  // ── Semánticos ─────────────────────────────────────────────────────────
  static const Color success = Color(0xFF0E9C72);
  static const Color warning = Color(0xFFC97C17);
  static const Color error = Color(0xFFD64550);
  static const Color info = Color(0xFF2E7D9A);

  // ── Neutros claros ─────────────────────────────────────────────────────
  static const Color canvas = Color(0xFFF5F6F1);
  static const Color surface = Color(0xFFFFFFFF);
  static const Color surfaceMuted = Color(0xFFECEFEA);
  static const Color surfaceSunken = Color(0xFFE2E7E0);
  static const Color line = Color(0xFFE3E7E0);
  static const Color lineStrong = Color(0xFFC9D2CB);
  static const Color ink = Color(0xFF122530);
  static const Color inkSecondary = Color(0xFF495B63);
  static const Color inkTertiary = Color(0xFF7C8C92);
  static const Color oceanContainer = Color(0xFFD7EEF2);
  static const Color onOceanContainer = Color(0xFF064251);
  static const Color aquaContainer = Color(0xFFD4F2F5);
  static const Color onAquaContainer = Color(0xFF064A55);
  static const Color errorContainer = Color(0xFFFBE6E7);
  static const Color onErrorContainer = Color(0xFF7E1C22);

  // ── Neutros oscuros ────────────────────────────────────────────────────
  static const Color canvasDark = Color(0xFF07141A);
  static const Color surfaceDark = Color(0xFF0C1C24);
  static const Color surfaceMutedDark = Color(0xFF122730);
  static const Color surfaceSunkenDark = Color(0xFF18323D);
  static const Color lineDark = Color(0xFF1C333D);
  static const Color lineStrongDark = Color(0xFF2A4651);
  static const Color inkDark = Color(0xFFE8F1F0);
  static const Color inkSecondaryDark = Color(0xFF9DB2B5);
  static const Color inkTertiaryDark = Color(0xFF6E868C);
  static const Color oceanContainerDark = Color(0xFF0A3B47);
  static const Color onOceanContainerDark = Color(0xFFCFEAEF);
  static const Color aquaContainerDark = Color(0xFF06333B);
  static const Color onAquaContainerDark = Color(0xFFB6F0F5);
  static const Color errorContainerDark = Color(0xFF431417);
  static const Color onErrorContainerDark = Color(0xFFFFD9DB);

  // ── Utilitarios ────────────────────────────────────────────────────────
  static const Color white = Color(0xFFFFFFFF);
  static const Color shadow = Color(0xFF0E2129);
  static const Color shadowDark = Color(0xFF000000);
  static const Color transparent = Color(0x00000000);
}

/// Identidad "Navaja" (barbería, spec 019 con la paleta Grafito de la 023):
/// grises neutros, texto blanco y dorado solo de acento. Siempre oscura. Los semánticos y el texto secundario están derivados para pasar
/// 4.5:1 sobre [superficie], [tarjeta] y sus contenedores.
abstract final class NavajaColors {
  static const Color canvas = Color(0xFF0B0B0C);
  static const Color superficie = Color(0xFF131315);
  static const Color tarjeta = Color(0xFF1A1A1D);
  static const Color borde = Color(0xFF2C2C31);
  static const Color laton = Color(0xFFE3B95C);
  static const Color ctaInicio = Color(0xFFF0CD7A);
  static const Color ctaFin = Color(0xFFC99A3E);
  static const Color ctaTexto = Color(0xFF111111);
  static const Color texto = Color(0xFFFFFFFF);

  /// Derivado de [texto]: más apagado, ≥4.5:1 sobre superficie y tarjeta.
  static const Color textoSecundario = Color(0xFFA8A8B0);

  /// Héroes: degradado grafito (no el CTA dorado).
  static const Color profundoInicio = Color(0xFF1F1F22);
  static const Color profundoMedio = Color(0xFF131315);
  static const Color profundoFin = Color(0xFF0B0B0C);

  /// Texto suave oscuro sobre los degradados dorados.
  static const Color ctaTextoSuave = Color(0xFF2B2416);

  /// Latón profundo decorativo (sin texto encima).
  static const Color latonProfundo = Color(0xFF9A7530);

  // Semánticos oscuros derivados.
  static const Color exito = Color(0xFF4FC995);
  static const Color alerta = Color(0xFFE8A93D);
  static const Color info = Color(0xFF6DB8D8);
  static const Color error = Color(0xFFF0707A);
  static const Color exitoContenedor = Color(0xFF10241B);
  static const Color alertaContenedor = Color(0xFF2B2110);

  // Roles del ColorScheme derivados del latón y las superficies.
  static const Color latonContenedor = Color(0xFF2A2414);
  static const Color bordeFuerte = Color(0xFF4A4A52);
  static const Color errorContenedor = Color(0xFF341417);
  static const Color onErrorContenedor = Color(0xFFFFB3B8);
}

/// Degradados de marca. Usarlos con moderación: héroes, CTA principal y
/// la marca; nunca de fondo en listas o formularios.
///
/// Contraste: [brand] termina en el aqua brillante y es SOLO decorativo
/// (barras, logo, halos sin contenido). Si encima va texto o un ícono
/// blanco, usar [brandStrong] o [deep], que terminan en
/// [LavaderoColors.aquaDeep] (blanco ≥5:1 en todo el recorrido; texto
/// secundario con [LavaderoColors.onBrandMuted]).
abstract final class LavaderoGradients {
  static const LinearGradient brand = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [LavaderoColors.ocean, LavaderoColors.aqua],
  );

  static const LinearGradient brandStrong = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [LavaderoColors.ocean, LavaderoColors.aquaDeep],
  );

  static const LinearGradient deep = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [
      LavaderoColors.oceanDeep,
      LavaderoColors.ocean,
      LavaderoColors.aquaDeep,
    ],
    stops: [0, 0.55, 1],
  );
}

/// Sombras difusas (no la elevación dura de Material): dan profundidad sin
/// ensuciar. En oscuro casi no se ven; ahí la separación la da el borde.
abstract final class LavaderoShadows {
  static List<BoxShadow> soft(Brightness brightness) => [
    BoxShadow(
      color: brightness == Brightness.light
          ? LavaderoColors.shadow.withValues(alpha: 0.06)
          : LavaderoColors.shadowDark.withValues(alpha: 0.30),
      blurRadius: 24,
      offset: const Offset(0, 8),
    ),
    BoxShadow(
      color: brightness == Brightness.light
          ? LavaderoColors.shadow.withValues(alpha: 0.04)
          : LavaderoColors.shadowDark.withValues(alpha: 0.20),
      blurRadius: 4,
      offset: const Offset(0, 1),
    ),
  ];

  static List<BoxShadow> glow(Color color) => [
    BoxShadow(
      color: color.withValues(alpha: 0.32),
      blurRadius: 28,
      offset: const Offset(0, 12),
    ),
  ];
}

/// Espaciado base (múltiplos de 4dp) para paddings/gaps consistentes.
abstract final class LavaderoSpacing {
  static const double xxs = 2;
  static const double xs = 4;
  static const double sm = 8;

  /// 12: entre `sm` y `md` (antes se escribía `sm + xs` por todos lados).
  static const double smd = 12;
  static const double md = 16;
  static const double lg = 24;
  static const double xl = 32;
  static const double xxl = 48;
  static const double xxxl = 64;
}

/// Radios de borde estándar.
abstract final class LavaderoRadii {
  static const double xs = 6;
  static const double sm = 10;
  static const double md = 14;
  static const double lg = 20;
  static const double xl = 28;

  /// Redondeo total — pills/badges/chips.
  static const double full = 999;
}

/// Tamaños con nombre (anchos máximos, alturas de control, íconos) para no
/// repartir números mágicos por las pantallas.
abstract final class LavaderoSizes {
  static const double controlHeight = 52;
  static const double controlHeightSm = 40;

  /// Área táctil mínima (Material/WCAG 2.5.8): ningún control tocable en
  /// móvil por debajo de esto, aunque se vea más compacto.
  static const double minTapTarget = 48;
  static const double iconSm = 16;
  static const double iconMd = 20;
  static const double iconLg = 24;
  static const double iconXl = 32;
  static const double avatarSm = 32;
  static const double avatarMd = 40;
  static const double avatarLg = 56;
  static const double dialogWidth = 440;
  static const double formMaxWidth = 420;
  static const double contentMaxWidth = 1200;
  static const double sidebarWidth = 248;
  static const double sidebarCollapsedWidth = 76;

  /// El carro de `CarroLavado` en la tarjeta de la próxima reserva
  /// (proporción del perfil, 520 × 190).
  static const double carroTarjetaAncho = 112;
  static const double carroTarjetaAlto = 41;

  /// Grosor de líneas divisorias explícitas (`Divider(height: hairline)`).
  static const double hairline = 1;

  /// Trazo de los spinners chicos en línea (ver `InlineSpinner`).
  static const double spinnerStroke = 2;

  /// Halo del ícono de `EmptyState` y su ancho máximo de texto.
  static const double emptyStateIcon = 88;
  static const double emptyStateMaxWidth = 360;

  /// Alto mínimo de un `EmptyState` embebido en una lista/tarjeta.
  static const double emptyStateMinHeight = 280;

  /// Alto de la cabecera de marca de `AuthLayout` en móvil.
  static const double authHeaderHeight = 220;

  /// Logo: rail compacto / barra lateral / auth / héroes / splash.
  static const double logoSm = 34;
  static const double logoMd = 40;
  static const double logoLg = 56;
  static const double logoXl = 72;

  /// Esqueletos de carga del resumen de ventas (dashboard y reportes).
  static const double skeletonKpiHeight = 150;
  static const double skeletonKpiWidth = 260;
  static const double skeletonPanelHeight = 240;

  /// Inicio premium del cliente (spec 023): alto del héroe con foto (fracción
  /// de la pantalla, acotada), de las tarjetas con foto y del carrusel.
  static const double heroeInmersivoFraccion = 0.82;
  static const double heroeInmersivoMin = 560;
  static const double heroeInmersivoMax = 780;
  static const double tarjetaFotoAlto = 236;
  static const double carruselAlto = 380;
  static const double carruselFraccion = 0.78;
  static const double carruselFraccionAncha = 0.42;
  static const double barraProgreso = 3;
}

/// Anchos a partir de los cuales cambia el layout.
abstract final class LavaderoBreakpoints {
  /// Barras de herramientas y filas que bajan sus acciones debajo.
  static const double compact = 720;

  /// `AuthLayout`: panel de marca + formulario lado a lado.
  static const double authWide = 900;

  /// KPIs del resumen de ventas: 2 columnas desde aquí, 4 desde [kpis4].
  static const double kpis2 = 560;
  static const double kpis4 = 1000;

  /// Shell de `admin_web`: barra lateral completa (debajo, rail de íconos).
  static const double shellWide = 1100;
}

/// Duraciones y curvas: movimiento corto y con desaceleración, nunca rebotes.
abstract final class LavaderoMotion {
  static const Duration fast = Duration(milliseconds: 140);
  static const Duration normal = Duration(milliseconds: 240);
  static const Duration slow = Duration(milliseconds: 420);
  static const Duration stagger = Duration(milliseconds: 45);

  /// Un recorrido del brillo de los esqueletos de carga.
  static const Duration shimmer = Duration(milliseconds: 1400);
  static const Curve emphasized = Curves.easeOutCubic;
  static const Curve standard = Curves.easeInOutCubic;

  /// Movimiento ligado al scroll: recorrido y duración de entrada de los
  /// elementos, cuenta de las cifras y fracción del scroll que recorre el
  /// fondo de un héroe (el fondo va más lento que el contenido).
  static const double revealDistancia = 24.0;
  static const Duration revealDuracion = Duration(milliseconds: 360);
  static const Duration conteoDuracion = Duration(milliseconds: 900);
  static const double parallaxFactor = 0.35;

  /// Inicio premium del cliente (spec 023). Inclinación máxima de una tarjeta
  /// que sigue al puntero (radianes) y profundidad de la perspectiva.
  static const double inclinacionMax = 0.12;
  static const double perspectiva = 0.0012;

  /// Píxeles que se mueve la foto del héroe siguiendo al mouse y zoom que gana
  /// al bajar.
  static const double punteroDesplazamiento = 14.0;
  static const double heroeZoom = 0.10;

  /// Escena ligada al scroll: zoom de cada foto durante su tramo y cuántas
  /// pantallas de recorrido toma pasar de una foto a la siguiente.
  static const double escenaZoom = 0.14;
  static const double escenaPantallasPorFoto = 0.85;

  /// Carrusel: cuánto se encogen y atenúan las tarjetas que no están al centro.
  static const double carruselEscalaLateral = 0.12;
  static const double carruselOpacidadLateral = 0.45;
}

/// Jerarquía tipográfica sobre Plus Jakarta Sans (empaquetada en
/// `lavadero_core/assets/fonts`, OFL). Titulares compactos y pesados,
/// cuerpo con aire; las cifras usan dígitos tabulares para que montos y
/// horas no "bailen" al cambiar.
abstract final class LavaderoTypography {
  static const String fontFamily = 'packages/lavadero_core/PlusJakartaSans';

  /// Titulares de la identidad Navaja (solo `display*` y `headline*`).
  static const String fuenteNavaja = 'packages/lavadero_core/BebasNeue';

  static const List<FontFeature> tabular = [FontFeature.tabularFigures()];

  /// Espaciado de una etiqueta corta en mayúsculas sobre una foto ("HOLA, ANA").
  static const double trackingEtiqueta = 2;

  static TextTheme apply(TextTheme base, {String? fuenteTitulares}) {
    TextStyle? tight(TextStyle? s, FontWeight w, double tracking) =>
        s?.copyWith(fontWeight: w, letterSpacing: tracking, height: 1.15);

    final tema = base
        .copyWith(
          displayLarge: tight(base.displayLarge, FontWeight.w800, -1.5),
          displayMedium: tight(base.displayMedium, FontWeight.w800, -1.2),
          displaySmall: tight(base.displaySmall, FontWeight.w800, -0.9),
          headlineLarge: tight(base.headlineLarge, FontWeight.w800, -0.8),
          headlineMedium: tight(base.headlineMedium, FontWeight.w700, -0.6),
          headlineSmall: tight(base.headlineSmall, FontWeight.w700, -0.4),
          titleLarge: base.titleLarge?.copyWith(
            fontWeight: FontWeight.w700,
            letterSpacing: -0.2,
          ),
          titleMedium: base.titleMedium?.copyWith(
            fontWeight: FontWeight.w700,
            letterSpacing: -0.1,
          ),
          titleSmall: base.titleSmall?.copyWith(fontWeight: FontWeight.w600),
          bodyLarge: base.bodyLarge?.copyWith(height: 1.5),
          bodyMedium: base.bodyMedium?.copyWith(height: 1.5),
          bodySmall: base.bodySmall?.copyWith(height: 1.45),
          labelLarge: base.labelLarge?.copyWith(
            fontWeight: FontWeight.w700,
            letterSpacing: 0.1,
          ),
          labelMedium: base.labelMedium?.copyWith(
            fontWeight: FontWeight.w600,
            letterSpacing: 0.2,
          ),
          labelSmall: base.labelSmall?.copyWith(
            fontWeight: FontWeight.w700,
            letterSpacing: 0.6,
          ),
        )
        .apply(fontFamily: fontFamily);
    if (fuenteTitulares == null) return tema;

    // Bebas Neue solo tiene peso regular y es condensada: sin negrita
    // sintética y con algo de espaciado.
    TextStyle? titular(TextStyle? s) => s?.copyWith(
      fontFamily: fuenteTitulares,
      fontWeight: FontWeight.w400,
      letterSpacing: 0.6,
      height: 1.1,
    );
    return tema.copyWith(
      displayLarge: titular(tema.displayLarge),
      displayMedium: titular(tema.displayMedium),
      displaySmall: titular(tema.displaySmall),
      headlineLarge: titular(tema.headlineLarge),
      headlineMedium: titular(tema.headlineMedium),
      headlineSmall: titular(tema.headlineSmall),
    );
  }
}
