/// Public employee data available when booking at a branch.
class Profesional {
  const Profesional({required this.id, required this.nombre});

  factory Profesional.fromJson(Map<String, dynamic> json) =>
      Profesional(id: json['id'] as String, nombre: json['nombre'] as String);

  final String id;
  final String nombre;
}
