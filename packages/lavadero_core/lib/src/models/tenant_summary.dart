import '../vertical/vertical.dart';

/// Resultado de `GET /api/v1/tenants?query=` y de `GET /api/v1/negocio`.
class TenantSummary {
  const TenantSummary({
    required this.id,
    required this.slug,
    required this.nombre,
    this.vertical = Vertical.lavadero,
  });

  factory TenantSummary.fromJson(Map<String, dynamic> json) => TenantSummary(
    id: json['id'] as String,
    slug: json['slug'] as String,
    nombre: json['nombre'] as String,
    // Un backend anterior a la spec 017 no la envía: lavadero.
    vertical: Vertical.fromApi(json['vertical'] as String?),
  );

  final String id;
  final String slug;
  final String nombre;
  final Vertical vertical;

  Map<String, dynamic> toJson() => {
    'id': id,
    'slug': slug,
    'nombre': nombre,
    'vertical': vertical.name.toUpperCase(),
  };

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is TenantSummary &&
          other.id == id &&
          other.slug == slug &&
          other.nombre == nombre &&
          other.vertical == vertical;

  @override
  int get hashCode => Object.hash(id, slug, nombre, vertical);

  @override
  String toString() => 'TenantSummary(id: $id, slug: $slug, nombre: $nombre)';
}
