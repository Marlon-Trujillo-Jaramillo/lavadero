import 'package:flutter/widgets.dart';
import 'package:lavadero_core/lavadero_core.dart';

/// Fotos y textos del inicio premium del cliente por vertical (spec 023). Las
/// fotos son assets de la app (`assets/verticales/<vertical>/`, origen y
/// licencia en su `ORIGEN.md`): no dependen de la red.
class ContenidoInicio {
  const ContenidoInicio._({
    required this.carpeta,
    required this.titular,
    required this.tituloEscena,
    required this.tituloGaleria,
    required this.escena,
    required this.galeria,
  });

  final String carpeta;

  /// Frase grande del héroe.
  final String titular;
  final String tituloEscena;
  final String tituloGaleria;

  /// (archivo, título, texto) de cada cuadro de la escena.
  final List<(String, String, String)> escena;

  /// Archivos de la galería.
  final List<String> galeria;

  static ContenidoInicio de(Vertical vertical) => switch (vertical) {
    Vertical.barberia => _barberia,
    Vertical.lavadero => _lavadero,
  };

  static const _barberia = ContenidoInicio._(
    carpeta: 'barberia',
    titular: 'Tu silla te espera',
    tituloEscena: 'El ritual',
    tituloGaleria: 'Nuestro trabajo',
    escena: [
      ('escena_1_corte', 'El corte', 'Tijera y peine, a tu medida.'),
      ('escena_2_fade', 'El fade', 'Degradado limpio, sin saltos.'),
      ('escena_3_barba', 'La barba', 'Perfilada a navaja, línea por línea.'),
      ('escena_4_toalla', 'Toalla caliente', 'El cierre completo, sin afán.'),
    ],
    galeria: ['galeria_1', 'galeria_2', 'galeria_3', 'galeria_4'],
  );

  static const _lavadero = ContenidoInicio._(
    carpeta: 'lavadero',
    titular: 'Brillo de agencia',
    tituloEscena: 'Así lo lavamos',
    tituloGaleria: 'Así queda',
    escena: [
      (
        'escena_1_espuma',
        'Espuma activa',
        'Afloja el barro sin rayar la pintura.',
      ),
      ('escena_2_llantas', 'Rines y llantas', 'A mano, rayo por rayo.'),
      ('escena_3_enjuague', 'Enjuague', 'Agua a presión, de arriba abajo.'),
      ('escena_4_brillo', 'Brillo', 'Secado y acabado que se nota.'),
    ],
    galeria: [
      'escena_4_brillo',
      'escena_1_espuma',
      'escena_2_llantas',
      'escena_3_enjuague',
    ],
  );

  ImageProvider imagen(String archivo) =>
      AssetImage('assets/verticales/$carpeta/$archivo.jpg');

  ImageProvider get heroe => imagen('heroe');

  List<EscenaCuadro> get cuadros => [
    for (final (archivo, titulo, texto) in escena)
      EscenaCuadro(imagen: imagen(archivo), titulo: titulo, texto: texto),
  ];

  /// Foto de la tarjeta del servicio en la posición [i] (se repiten en ciclo).
  ImageProvider fotoServicio(int i) {
    final todas = [...galeria, for (final e in escena) e.$1];
    return imagen(todas[i % todas.length]);
  }
}
