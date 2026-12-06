import 'package:admin_web/app/di/modo_demo.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

void main() {
  test('en el demo del lavadero, una sesión de barbería es ajena', () {
    expect(
      esSesionAjenaAlDemo(
        demo: true,
        negocio: Vertical.barberia,
        compilada: Vertical.lavadero,
      ),
      isTrue,
    );
  });

  test('la sesión de la misma vertical o sin negocio no es ajena', () {
    for (final negocio in [Vertical.lavadero, null]) {
      expect(
        esSesionAjenaAlDemo(
          demo: true,
          negocio: negocio,
          compilada: Vertical.lavadero,
        ),
        isFalse,
      );
    }
  });

  test('fuera del demo una app atiende negocios de cualquier vertical', () {
    expect(
      esSesionAjenaAlDemo(
        demo: false,
        negocio: Vertical.barberia,
        compilada: Vertical.lavadero,
      ),
      isFalse,
    );
  });
}
