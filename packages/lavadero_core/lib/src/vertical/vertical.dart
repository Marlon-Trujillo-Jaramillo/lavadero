/// Tipo de negocio (spec 017). Decide las palabras de las apps; el motor de
/// citas es el mismo.
enum Vertical {
  lavadero,
  barberia;

  /// Valor de la API (`LAVADERO`, `BARBERIA`) o del `--dart-define=VERTICAL`
  /// (en minúsculas). Vacío o desconocido: lavadero.
  static Vertical fromApi(String? valor) {
    final buscado = valor?.toLowerCase();
    return Vertical.values.firstWhere(
      (v) => v.name == buscado,
      orElse: () => Vertical.lavadero,
    );
  }

  /// Vertical con la que se compiló la app: la de las pantallas antes de
  /// saber el negocio (`flutter run --dart-define=VERTICAL=barberia`).
  static Vertical get deCompilacion =>
      fromApi(const String.fromEnvironment('VERTICAL'));
}
