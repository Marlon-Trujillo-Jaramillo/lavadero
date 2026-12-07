import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../application/pregunta_datos_controller.dart';

const _maxPregunta = 300;

/// Cortos a propósito: un chip no parte su texto en dos líneas y a 390 px caben unos 22 caracteres.
const _ejemplos = [
  '¿Cuánto vendí ayer?',
  'Lo más vendido del mes',
  'Insumos de este mes',
  'Comisiones de la semana',
];

/// Partes de un nombre de columna que indican un conteo, no dinero ("cantidad_ventas").
const _palabrasConteo = {
  'cantidad',
  'conteo',
  'numero',
  'num',
  'servicios',
  'reservas',
  'count',
  'hora',
};

/// Pregunta en lenguaje natural sobre los números del negocio (spec 030).
class PreguntaDatosView extends ConsumerStatefulWidget {
  const PreguntaDatosView({super.key});

  @override
  ConsumerState<PreguntaDatosView> createState() => _PreguntaDatosViewState();
}

class _PreguntaDatosViewState extends ConsumerState<PreguntaDatosView> {
  final _pregunta = TextEditingController();

  @override
  void dispose() {
    _pregunta.dispose();
    super.dispose();
  }

  void _preguntar() => ref
      .read(preguntaDatosControllerProvider.notifier)
      .preguntar(_pregunta.text);

  void _ejemplo(String texto) {
    _pregunta.text = texto;
    _preguntar();
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final state = ref.watch(preguntaDatosControllerProvider);
    final respuesta = state.respuesta;
    return LavaderoCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('Pregúntale a tus números', style: theme.textTheme.titleMedium),
          const SizedBox(height: LavaderoSpacing.md),
          TextField(
            controller: _pregunta,
            maxLength: _maxPregunta,
            textInputAction: TextInputAction.send,
            decoration: const InputDecoration(
              labelText: 'Pregunta',
              hintText: '¿Cuánto vendí ayer?',
            ),
            onSubmitted: (_) => _preguntar(),
          ),
          const SizedBox(height: LavaderoSpacing.sm),
          Wrap(
            spacing: LavaderoSpacing.sm,
            runSpacing: LavaderoSpacing.sm,
            children: [
              for (final ejemplo in _ejemplos)
                ActionChip(
                  label: Text(ejemplo),
                  onPressed: state.isLoading ? null : () => _ejemplo(ejemplo),
                ),
            ],
          ),
          const SizedBox(height: LavaderoSpacing.md),
          Align(
            alignment: Alignment.centerRight,
            child: ValueListenableBuilder<TextEditingValue>(
              valueListenable: _pregunta,
              builder: (context, valor, _) => LoadingButton(
                onPressed: valor.text.trim().isEmpty ? null : _preguntar,
                isLoading: state.isLoading,
                icon: Icons.search_rounded,
                child: const Text('Preguntar'),
              ),
            ),
          ),
          if (state.errorMessage != null) ...[
            const SizedBox(height: LavaderoSpacing.md),
            Semantics(
              liveRegion: true,
              child: ErrorBanner(message: state.errorMessage!),
            ),
          ],
          if (respuesta != null) ...[
            const SizedBox(height: LavaderoSpacing.lg),
            Semantics(
              liveRegion: true,
              child: _Resultado(respuesta: respuesta),
            ),
          ],
        ],
      ),
    );
  }
}

/// Solo una columna `decimal` de la base (precios, montos, sumas) puede ser dinero, y no si se
/// llama como un conteo. No se decide por `int`/`double`: en la web `80000.00` llega como `int`.
/// Los negocios de Lavadero facturan en COP.
String _formatear(Object? valor, String columna, String tipo) {
  if (valor == null) return '—';
  if (valor is num && tipo == 'decimal') {
    final partes = columna
        .toLowerCase()
        .split(RegExp(r'[^a-zñáéíóú]+'))
        .where((p) => p.isNotEmpty);
    if (!partes.any(_palabrasConteo.contains)) {
      return Formato.moneda(valor, 'COP');
    }
    final texto = valor.toDouble().toStringAsFixed(2);
    return texto.endsWith('.00') ? texto.substring(0, texto.length - 3) : texto;
  }
  return '$valor';
}

/// Por debajo de este ancho una tabla esconde los valores tras un scroll horizontal (a 390 px un
/// nombre largo de servicio ya empuja la segunda columna fuera de la pantalla).
const _anchoTabla = 480.0;

String _celda(RespuestaDatos r, List<Object?> fila, int i) =>
    _formatear(i < fila.length ? fila[i] : null, r.columnas[i], _tipo(r, i));

/// En pantallas angostas: cada fila es un bloque, el primer valor arriba y los demás como
/// "columna … valor".
class _FilasCompactas extends StatelessWidget {
  const _FilasCompactas({required this.respuesta});

  final RespuestaDatos respuesta;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final secundario = theme.textTheme.bodyMedium?.copyWith(
      color: theme.colorScheme.onSurfaceVariant,
    );
    return Column(
      children: [
        for (final (n, fila) in respuesta.filas.indexed) ...[
          if (n > 0) const Divider(),
          Padding(
            padding: const EdgeInsets.symmetric(vertical: LavaderoSpacing.xs),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(
                  _celda(respuesta, fila, 0),
                  style: theme.textTheme.titleSmall,
                ),
                for (var i = 1; i < respuesta.columnas.length; i++)
                  Row(
                    children: [
                      Expanded(
                        child: Text(
                          _titulo(respuesta.columnas[i]),
                          style: secundario,
                        ),
                      ),
                      const SizedBox(width: LavaderoSpacing.sm),
                      Text(
                        _celda(respuesta, fila, i),
                        style: theme.textTheme.bodyMedium,
                      ),
                    ],
                  ),
              ],
            ),
          ),
        ],
      ],
    );
  }
}

/// "comision_total" -> "comision total": el alias lo escribe el modelo.
String _titulo(String columna) => columna.replaceAll('_', ' ');

String _tipo(RespuestaDatos r, int i) =>
    i < r.tipos.length ? r.tipos[i] : 'texto';

class _Resultado extends StatelessWidget {
  const _Resultado({required this.respuesta});

  final RespuestaDatos respuesta;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    if (!respuesta.esResultado) {
      return Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(
            Icons.info_outline_rounded,
            size: LavaderoSizes.iconMd,
            color: scheme.onSurfaceVariant,
          ),
          const SizedBox(width: LavaderoSpacing.sm),
          Expanded(
            child: Text(
              respuesta.mensaje ?? 'No pude responder esa pregunta.',
              style: theme.textTheme.bodyMedium,
            ),
          ),
        ],
      );
    }
    if (respuesta.filas.isEmpty) {
      return const EmptyState(
        icon: Icons.query_stats_rounded,
        title: 'No hay datos para esa pregunta',
      );
    }
    final unico = respuesta.filas.length == 1 && respuesta.columnas.length == 1;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (respuesta.titulo != null)
          Text(respuesta.titulo!, style: theme.textTheme.titleSmall),
        const SizedBox(height: LavaderoSpacing.sm),
        if (unico)
          Text(
            _formatear(
              respuesta.filas.first.first,
              respuesta.columnas.first,
              _tipo(respuesta, 0),
            ),
            style: theme.textTheme.headlineMedium,
          )
        else
          LayoutBuilder(
            builder: (context, constraints) =>
                constraints.maxWidth < _anchoTabla
                ? _FilasCompactas(respuesta: respuesta)
                : SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: DataTable(
                      columns: [
                        for (final columna in respuesta.columnas)
                          DataColumn(label: Text(_titulo(columna))),
                      ],
                      rows: [
                        for (final fila in respuesta.filas)
                          DataRow(
                            cells: [
                              for (
                                var i = 0;
                                i < respuesta.columnas.length;
                                i++
                              )
                                DataCell(
                                  Text(
                                    _formatear(
                                      i < fila.length ? fila[i] : null,
                                      respuesta.columnas[i],
                                      _tipo(respuesta, i),
                                    ),
                                  ),
                                ),
                            ],
                          ),
                      ],
                    ),
                  ),
          ),
        if (respuesta.truncado) ...[
          const SizedBox(height: LavaderoSpacing.sm),
          Text(
            'Se muestran las primeras 200 filas.',
            style: theme.textTheme.bodySmall?.copyWith(
              color: scheme.onSurfaceVariant,
            ),
          ),
        ],
        if (respuesta.sql != null)
          Material(
            type: MaterialType.transparency,
            child: ExpansionTile(
              tilePadding: EdgeInsets.zero,
              shape: const Border(),
              collapsedShape: const Border(),
              title: const Text('Ver consulta'),
              children: [
                Align(
                  alignment: Alignment.centerLeft,
                  child: SelectableText(
                    respuesta.sql!,
                    style: theme.textTheme.bodySmall,
                  ),
                ),
              ],
            ),
          ),
      ],
    );
  }
}
