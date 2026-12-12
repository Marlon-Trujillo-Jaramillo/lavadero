import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../application/pregunta_negocio_controller.dart';

const _maxPregunta = 300;

// Etiqueta corta (a 390 px un chip no debe partir su texto) y la pregunta completa que se envía.
const _ejemplos = [
  ('Agenda de mañana', '¿Cómo va la agenda de mañana?'),
  ('Qué comprar', '¿Qué me falta comprar?'),
  ('Qué facturar', '¿Qué me falta por facturar?'),
];

/// Pregunta en lenguaje natural sobre el negocio (spec 031).
class PreguntaNegocioView extends ConsumerStatefulWidget {
  const PreguntaNegocioView({super.key});

  @override
  ConsumerState<PreguntaNegocioView> createState() =>
      _PreguntaNegocioViewState();
}

class _PreguntaNegocioViewState extends ConsumerState<PreguntaNegocioView> {
  final _pregunta = TextEditingController();

  @override
  void dispose() {
    _pregunta.dispose();
    super.dispose();
  }

  void _preguntar() => ref
      .read(preguntaNegocioControllerProvider.notifier)
      .preguntar(_pregunta.text);

  void _ejemplo(String texto) {
    _pregunta.text = texto;
    _preguntar();
  }

  /// La tarjeta va al final del Dashboard: sin esto la respuesta aparece fuera
  /// de la pantalla y parece que el botón no hizo nada.
  void _mostrarRespuesta() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      Scrollable.ensureVisible(
        context,
        duration: MediaQuery.disableAnimationsOf(context)
            ? Duration.zero
            : LavaderoMotion.normal,
        curve: LavaderoMotion.standard,
      );
    });
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    ref.listen(preguntaNegocioControllerProvider, (_, actual) {
      if (!actual.isLoading) _mostrarRespuesta();
    });
    final state = ref.watch(preguntaNegocioControllerProvider);
    final respuesta = state.respuesta;
    return LavaderoCard(
      padding: const EdgeInsets.all(LavaderoSpacing.lg),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('Pregúntale a tu negocio', style: theme.textTheme.titleMedium),
          const SizedBox(height: LavaderoSpacing.xs),
          Text(
            'Agenda de hoy y mañana, insumos por comprar y servicios por facturar.',
            style: theme.textTheme.bodySmall?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: LavaderoSpacing.md),
          TextField(
            controller: _pregunta,
            maxLength: _maxPregunta,
            textInputAction: TextInputAction.send,
            decoration: const InputDecoration(
              labelText: 'Pregunta',
              hintText: '¿Cómo va la agenda de mañana?',
            ),
            onSubmitted: (_) => _preguntar(),
          ),
          const SizedBox(height: LavaderoSpacing.sm),
          Wrap(
            spacing: LavaderoSpacing.sm,
            runSpacing: LavaderoSpacing.sm,
            children: [
              for (final (etiqueta, pregunta) in _ejemplos)
                ActionChip(
                  label: Text(etiqueta),
                  tooltip: pregunta,
                  onPressed: state.isLoading ? null : () => _ejemplo(pregunta),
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
              child: _Respuesta(respuesta: respuesta),
            ),
          ],
        ],
      ),
    );
  }
}

class _Respuesta extends StatelessWidget {
  const _Respuesta({required this.respuesta});

  final RespuestaNegocio respuesta;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        for (final linea in respuesta.texto.split('\n'))
          if (linea.startsWith('• '))
            Padding(
              padding: const EdgeInsets.only(bottom: LavaderoSpacing.xs),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('•', style: theme.textTheme.bodyMedium),
                  const SizedBox(width: LavaderoSpacing.sm),
                  Expanded(
                    child: Text(
                      linea.substring(2),
                      style: theme.textTheme.bodyMedium,
                    ),
                  ),
                ],
              ),
            )
          else if (linea.isEmpty)
            const SizedBox(height: LavaderoSpacing.sm)
          else
            Text(linea, style: theme.textTheme.bodyMedium),
        const SizedBox(height: LavaderoSpacing.sm),
        Text(
          respuesta.motor == 'grafo'
              ? 'Respondió el asistente con IA'
              : 'Respondió el asistente sin IA',
          style: theme.textTheme.bodySmall?.copyWith(
            color: theme.colorScheme.onSurfaceVariant,
          ),
        ),
      ],
    );
  }
}
