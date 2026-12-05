import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart' show ScrollCacheExtent;
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

Widget _app(Widget child, {bool disableAnimations = false}) => MaterialApp(
  home: MediaQuery(
    data: MediaQueryData(disableAnimations: disableAnimations),
    child: Scaffold(body: child),
  ),
);

double _opacidad(WidgetTester tester, Finder f) {
  expect(f, findsOneWidget);
  final o = find.ancestor(
    of: f,
    matching: find.byType(Opacity, skipOffstage: false),
  );
  if (o.evaluate().isEmpty) return 1;
  return tester.widget<Opacity>(o.first).opacity;
}

Finder _item(int i) => find.text('item $i', skipOffstage: false);

class _Contador extends StatelessWidget {
  const _Contador(this.texto, this.alConstruir);
  final String texto;
  final VoidCallback alConstruir;

  @override
  Widget build(BuildContext context) {
    alConstruir();
    return Text(texto);
  }
}

// Viewport de 300 px: el ítem 4 queda fuera de pantalla pero dentro del
// margen de construcción del ListView (250 px, explícito).
Widget _lista({required Widget Function(int) item, int n = 100}) => Align(
  alignment: Alignment.topCenter,
  child: SizedBox(
    height: 300,
    child: ListView.builder(
      itemCount: n,
      itemExtent: 100,
      scrollCacheExtent: const ScrollCacheExtent.pixels(250),
      itemBuilder: (_, i) => ScrollReveal(index: i, child: item(i)),
    ),
  ),
);

void main() {
  testWidgets('a) ConteoAnimado llega al valor final', (tester) async {
    await tester.pumpWidget(
      _app(ConteoAnimado(valor: 35000, formato: (n) => 'S/ ${n.round()}')),
    );
    expect(find.text('S/ 35000'), findsNothing);
    await tester.pump(); // arranca el ticker
    await tester.pump(LavaderoMotion.conteoDuracion);
    expect(find.text('S/ 35000'), findsOneWidget);
    // El lector de pantalla oye el valor final desde el primer cuadro.
    expect(find.bySemanticsLabel('S/ 35000'), findsOneWidget);
  });

  testWidgets('a) ConteoAnimado sin animaciones: final en el primer pump', (
    tester,
  ) async {
    await tester.pumpWidget(
      _app(
        ConteoAnimado(valor: 35000, formato: (n) => 'S/ ${n.round()}'),
        disableAnimations: true,
      ),
    );
    expect(find.text('S/ 35000'), findsOneWidget);
  });

  testWidgets('b) ScrollReveal fuera de pantalla: oculto hasta hacer scroll', (
    tester,
  ) async {
    await tester.pumpWidget(_app(_lista(item: (i) => Text('item $i'))));
    await tester.pump();
    expect(_opacidad(tester, _item(4)), 0);
    await tester.drag(find.byType(ListView), const Offset(0, -300));
    await tester.pumpAndSettle();
    expect(_opacidad(tester, _item(4)), 1);
    // Al volver arriba no se vuelve a ocultar.
    await tester.drag(find.byType(ListView), const Offset(0, 300));
    await tester.pumpAndSettle();
    expect(_opacidad(tester, _item(4)), 1);
  });

  testWidgets('b) ScrollReveal con animaciones reducidas: visible sin scroll', (
    tester,
  ) async {
    await tester.pumpWidget(
      _app(_lista(item: (i) => Text('item $i')), disableAnimations: true),
    );
    await tester.pump();
    expect(_opacidad(tester, _item(4)), 1);
  });

  testWidgets('b) ScrollReveal visible al inicio entra con escalonado', (
    tester,
  ) async {
    await tester.pumpWidget(_app(_lista(item: (i) => Text('item $i'))));
    await tester.pump();
    expect(_opacidad(tester, _item(0)), lessThan(1));
    await tester.pump(LavaderoMotion.revealDuracion);
    expect(_opacidad(tester, _item(0)), 1);
    expect(_opacidad(tester, _item(2)), 1);
  });

  testWidgets('c) CabeceraColapsable reduce la escala del título', (
    tester,
  ) async {
    await tester.pumpWidget(
      _app(
        CustomScrollView(
          slivers: [
            const CabeceraColapsable(titulo: 'Catálogo'),
            SliverList.builder(
              itemCount: 50,
              itemBuilder: (_, i) => SizedBox(height: 80, child: Text('f$i')),
            ),
          ],
        ),
      ),
    );
    double escala() => tester
        .widget<Transform>(find.byKey(CabeceraColapsable.claveTitulo))
        .transform
        .storage[0];
    expect(escala(), 1);
    await tester.drag(find.byType(CustomScrollView), const Offset(0, -300));
    await tester.pumpAndSettle();
    expect(escala(), lessThan(1));
  });

  testWidgets('d) hacer scroll no reconstruye el hijo de ScrollReveal', (
    tester,
  ) async {
    var builds = 0;
    await tester.pumpWidget(
      _app(_lista(item: (i) => _Contador('item $i', () => builds++))),
    );
    await tester.pumpAndSettle();
    final antes = builds;
    await tester.drag(find.byType(ListView), const Offset(0, -50));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 16));
    // Los ítems ya montados no se reconstruyen; solo entran los nuevos.
    expect(builds - antes, lessThanOrEqualTo(1));
    await tester.drag(find.byType(ListView), const Offset(0, 50));
    await tester.pumpAndSettle();
    final tras = builds;
    await tester.drag(find.byType(ListView), const Offset(0, -20));
    await tester.pump();
    expect(builds, tras);
  });

  testWidgets('ParallaxHeroe: el fondo cubre el héroe al inicio y al bajar', (
    tester,
  ) async {
    const heroe = Key('heroe');
    const fondo = Key('fondo');
    await tester.pumpWidget(
      MaterialApp(
        home: ListView(
          children: const [
            ParallaxHeroe(
              key: heroe,
              alto: 200,
              child: ColoredBox(key: fondo, color: Colors.black),
            ),
            SizedBox(height: 2000),
          ],
        ),
      ),
    );

    void cubre() {
      final h = tester.getRect(find.byKey(heroe));
      final f = tester.getRect(find.byKey(fondo));
      expect(f.top, lessThanOrEqualTo(h.top + 0.01));
      expect(f.bottom, greaterThanOrEqualTo(h.bottom - 0.01));
    }

    cubre();
    await tester.drag(find.byType(ListView), const Offset(0, -100));
    await tester.pump();
    cubre();
  });

  testWidgets('e) reducir movimiento y luego volver a activarlo no oculta', (
    tester,
  ) async {
    final reducido = ValueNotifier(true);
    await tester.pumpWidget(
      MaterialApp(
        home: ValueListenableBuilder<bool>(
          valueListenable: reducido,
          builder: (_, v, _) => MediaQuery(
            data: MediaQueryData(disableAnimations: v),
            child: Scaffold(body: _lista(item: (i) => Text('item $i'))),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    reducido.value = false;
    await tester.pumpAndSettle();
    expect(_opacidad(tester, _item(0)), 1);
  });

  testWidgets('f) un ítem que vuelve por scroll no repite la revelación', (
    tester,
  ) async {
    await tester.pumpWidget(_app(_lista(item: (i) => Text('item $i'))));
    await tester.pumpAndSettle();
    expect(_opacidad(tester, _item(0)), 1);
    await tester.drag(find.byType(ListView), const Offset(0, -2000));
    await tester.pumpAndSettle();
    await tester.drag(find.byType(ListView), const Offset(0, 2000));
    await tester.pump();
    expect(_item(0), findsOneWidget);
    expect(_opacidad(tester, _item(0)), 1);
  });

  testWidgets('g) ConteoAnimado muestra el valor nuevo al cambiar valor', (
    tester,
  ) async {
    final valor = ValueNotifier<num>(100);
    await tester.pumpWidget(
      _app(
        ValueListenableBuilder<num>(
          valueListenable: valor,
          builder: (_, v, _) =>
              ConteoAnimado(valor: v, formato: (n) => 'S/ ${n.round()}'),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(LavaderoMotion.conteoDuracion);
    expect(find.text('S/ 100'), findsOneWidget);
    valor.value = 250;
    await tester.pump();
    await tester.pump(LavaderoMotion.conteoDuracion);
    expect(find.text('S/ 250'), findsOneWidget);
  });

  testWidgets('h) ConteoAnimado cuenta si queda visible tras un cambio de '
      'layout', (tester) async {
    final alto = ValueNotifier<double>(2000);
    await tester.pumpWidget(
      _app(
        ValueListenableBuilder<double>(
          valueListenable: alto,
          builder: (_, h, _) => SingleChildScrollView(
            child: Column(
              children: [
                SizedBox(height: h),
                ConteoAnimado(valor: 50, formato: (n) => 'v${n.round()}'),
                const SizedBox(height: 1000),
              ],
            ),
          ),
        ),
      ),
    );
    await tester.pump();
    expect(find.text('v50'), findsNothing);
    alto.value = 100;
    await tester.pump();
    await tester.pump();
    await tester.pump(LavaderoMotion.conteoDuracion);
    expect(find.text('v50'), findsOneWidget);
  });
}
