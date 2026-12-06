import 'package:lavadero_core/lavadero_core.dart';

/// Build de demostración (`--dart-define=DEMO_MODE=true`): credenciales
/// precargadas y un panel por vertical (lavadero en `/lavadero-demo/`,
/// barbería en `/lavadero-demo/barberia/`).
const bool modoDemo = bool.fromEnvironment('DEMO_MODE');

/// En el demo cada panel es de UNA vertical. Los dos comparten origen en
/// GitHub Pages, y antes de separar las claves de sesión por vertical el
/// panel del lavadero pudo quedar con una sesión de la barbería guardada:
/// al restaurarla, el panel se convertía solo en el de la barbería. Esa
/// sesión ajena se cierra.
bool esSesionAjenaAlDemo({
  required bool demo,
  required Vertical? negocio,
  required Vertical compilada,
}) => demo && negocio != null && negocio != compilada;
