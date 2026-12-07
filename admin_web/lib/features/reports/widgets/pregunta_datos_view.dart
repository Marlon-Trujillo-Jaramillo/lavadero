import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../application/pregunta_datos_controller.dart';

const _maxPregunta = 300;
const _ejemplos = [
  '¿Cuánto vendí ayer?',
  '¿Qué servicio se vendió más este mes?',
  '¿Cuánto gasté en insumos este mes?',
  '¿Cuánta comisión lleva cada empleado esta semana?',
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

/// El backend manda los conteos como enteros y los valores `numeric` (precios, montos, sumas)
/// con dos decimales, que llegan como `double`: solo esos pueden ser dinero, y no si la columna
/// se llama como un conteo. Los negocios de Lavadero facturan en COP.
String _formatear(Object? valor, String columna) {
  if (valor == null) return '—';
  if (valor is int) return '$valor';
  if (valor is double) {
    final partes = columna
        .toLowerCase()
        .split(RegExp(r'[^a-zñáéíóú]+'))
        .where((p) => p.isNotEmpty);
    if (!partes.any(_palabrasConteo.contains)) {
      return Formato.moneda(valor, 'COP');
    }
    final texto = valor.toStringAsFixed(2);
    return texto.endsWith('.00') ? texto.substring(0, texto.length - 3) : texto;
  }
  return '$valor';
}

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
            _formatear(respuesta.filas.first.first, respuesta.columnas.first),
            style: theme.textTheme.headlineMedium,
          )
        else
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: DataTable(
              columns: [
                for (final columna in respuesta.columnas)
                  DataColumn(label: Text(columna)),
              ],
              rows: [
                for (final fila in respuesta.filas)
                  DataRow(
                    cells: [
                      for (var i = 0; i < respuesta.columnas.length; i++)
                        DataCell(
                          Text(
                            _formatear(
                              i < fila.length ? fila[i] : null,
                              respuesta.columnas[i],
                            ),
                          ),
                        ),
                    ],
                  ),
              ],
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
