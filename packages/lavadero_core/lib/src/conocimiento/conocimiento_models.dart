/// Categoría de un documento de la base de conocimiento.
enum CategoriaConocimiento {
  politica('POLITICA', 'Política'),
  preguntaFrecuente('PREGUNTA_FRECUENTE', 'Pregunta frecuente'),
  cuidados('CUIDADOS', 'Cuidados'),
  otro('OTRO', 'Otro');

  const CategoriaConocimiento(this.wireValue, this.label);

  final String wireValue;
  final String label;

  /// Un valor desconocido (backend más nuevo) se muestra como [otro].
  static CategoriaConocimiento fromWire(String? value) => values.firstWhere(
    (categoria) => categoria.wireValue == value,
    orElse: () => otro,
  );
}

/// Un documento que el asistente puede usar para responder a los clientes.
class DocumentoConocimiento {
  const DocumentoConocimiento({
    required this.id,
    required this.titulo,
    required this.categoria,
    required this.contenido,
    required this.activo,
    required this.fragmentos,
    required this.fragmentosSinVector,
    required this.actualizadoEn,
  });

  factory DocumentoConocimiento.fromJson(Map<String, dynamic> json) =>
      DocumentoConocimiento(
        id: json['id'] as String,
        titulo: json['titulo'] as String,
        categoria: CategoriaConocimiento.fromWire(json['categoria'] as String?),
        contenido: json['contenido'] as String,
        activo: json['activo'] as bool? ?? true,
        fragmentos: json['fragmentos'] as int? ?? 0,
        fragmentosSinVector: json['fragmentosSinVector'] as int? ?? 0,
        actualizadoEn:
            DateTime.tryParse(json['actualizadoEn'] as String? ?? '') ??
            DateTime.fromMillisecondsSinceEpoch(0, isUtc: true),
      );

  final String id;
  final String titulo;
  final CategoriaConocimiento categoria;
  final String contenido;
  final bool activo;
  final int fragmentos;
  final int fragmentosSinVector;
  final DateTime actualizadoEn;
}

/// Rama de la búsqueda híbrida que recuperó un fragmento.
enum OrigenFragmento {
  texto('TEXTO', 'Por palabras'),
  vector('VECTOR', 'Por significado'),
  ambas('AMBAS', 'Por ambas');

  const OrigenFragmento(this.wireValue, this.label);

  final String wireValue;
  final String label;

  /// Un valor desconocido se muestra como [texto], la rama que siempre existe.
  static OrigenFragmento fromWire(String? value) => values.firstWhere(
    (origen) => origen.wireValue == value,
    orElse: () => texto,
  );
}

/// Fragmento recuperado al probar una pregunta, con su puntaje RRF.
class FragmentoEncontrado {
  const FragmentoEncontrado({
    required this.documentoId,
    required this.titulo,
    required this.texto,
    required this.puntaje,
    required this.encontradoPor,
  });

  factory FragmentoEncontrado.fromJson(Map<String, dynamic> json) =>
      FragmentoEncontrado(
        documentoId: json['documentoId'] as String,
        titulo: json['titulo'] as String,
        texto: json['texto'] as String,
        puntaje: (json['puntaje'] as num).toDouble(),
        encontradoPor: OrigenFragmento.fromWire(
          json['encontradoPor'] as String?,
        ),
      );

  final String documentoId;
  final String titulo;
  final String texto;
  final double puntaje;
  final OrigenFragmento encontradoPor;
}
