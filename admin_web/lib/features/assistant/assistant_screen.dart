import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../shared/widgets/admin_page.dart';
import '../../app/di/terminos_provider.dart';
import 'application/asistente_controller.dart';
import 'conocimiento_tab.dart';

/// Simulador del asistente de WhatsApp: el dueño elige un cliente y le
/// escribe al asistente como lo haría ese cliente. Lo que reserve o cancele
/// el asistente es real y aparece en la agenda.
class AssistantScreen extends ConsumerStatefulWidget {
  const AssistantScreen({super.key});

  @override
  ConsumerState<AssistantScreen> createState() => _AssistantScreenState();
}

class _AssistantScreenState extends ConsumerState<AssistantScreen> {
  final _texto = TextEditingController();
  final _scroll = ScrollController();

  @override
  void dispose() {
    _texto.dispose();
    _scroll.dispose();
    super.dispose();
  }

  void _enviar([String? sugerencia]) {
    final texto = sugerencia ?? _texto.text;
    if (texto.trim().isEmpty) return;
    _texto.clear();
    ref.read(asistenteControllerProvider.notifier).enviar(texto);
  }

  void _bajarAlFinal() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!_scroll.hasClients) return;
      _scroll.animateTo(
        _scroll.position.maxScrollExtent,
        duration: LavaderoMotion.normal,
        curve: LavaderoMotion.emphasized,
      );
    });
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(asistenteControllerProvider);
    final controller = ref.read(asistenteControllerProvider.notifier);
    ref.listen(
      asistenteControllerProvider.select((s) => s.mensajes.length),
      (_, _) => _bajarAlFinal(),
    );

    return DefaultTabController(
      length: 2,
      child: AdminPage(
        toolbar: const TabBar(
          // Desplazable: a 390 px las pestañas de ancho fijo cortaban la etiqueta.
          isScrollable: true,
          tabAlignment: TabAlignment.start,
          tabs: [
            Tab(text: 'Simulador'),
            Tab(text: 'Conocimiento'),
          ],
        ),
        body: TabBarView(
          children: [
            _buildSimulador(state, controller),
            const ConocimientoTab(),
          ],
        ),
      ),
    );
  }

  Widget _buildSimulador(AsistenteState state, AsistenteController controller) {
    return Padding(
      padding: const EdgeInsets.only(bottom: LavaderoSpacing.lg),
      child: Column(
        children: [
          PageToolbar(
            leading: Wrap(
              spacing: LavaderoSpacing.sm,
              runSpacing: LavaderoSpacing.sm,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                _SelectorCliente(
                  clientes: state.clientes,
                  seleccionadoId: state.clienteId,
                  onCambiar: controller.elegirCliente,
                ),
                if (state.ultimaConIa != null)
                  _MotorPill(conIa: state.ultimaConIa!),
              ],
            ),
            actions: [
              OutlinedButton.icon(
                onPressed: state.mensajes.isEmpty ? null : controller.reiniciar,
                icon: const Icon(Icons.refresh_rounded),
                label: const Text('Nueva conversación'),
              ),
            ],
          ),
          if (state.errorMessage != null) ...[
            const SizedBox(height: LavaderoSpacing.md),
            ErrorBanner(
              message: state.errorMessage!,
              onRetry: state.clientes.isEmpty
                  ? controller.cargarClientes
                  : null,
            ),
          ],
          const SizedBox(height: LavaderoSpacing.lg),
          Expanded(
            child: LavaderoCard(
              padding: EdgeInsets.zero,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _CabeceraChat(
                    cliente: state.cliente,
                    terminos: ref.watch(terminosProvider),
                  ),
                  const Divider(height: LavaderoSizes.hairline),
                  Expanded(
                    child: state.mensajes.isEmpty
                        ? _Bienvenida(
                            sugerencias: ref
                                .watch(terminosProvider)
                                .ejemplosAsistente,
                            habilitado:
                                state.clienteId != null && !state.enviando,
                            onElegir: _enviar,
                          )
                        : ListView.builder(
                            controller: _scroll,
                            padding: const EdgeInsets.all(LavaderoSpacing.lg),
                            itemCount:
                                state.mensajes.length +
                                (state.enviando ? 1 : 0),
                            itemBuilder: (context, i) =>
                                i < state.mensajes.length
                                ? _Burbuja(mensaje: state.mensajes[i])
                                : const _Escribiendo(),
                          ),
                  ),
                  const Divider(height: LavaderoSizes.hairline),
                  _CajaTexto(
                    controller: _texto,
                    habilitado: state.clienteId != null && !state.enviando,
                    onEnviar: _enviar,
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _SelectorCliente extends StatelessWidget {
  const _SelectorCliente({
    required this.clientes,
    required this.seleccionadoId,
    required this.onCambiar,
  });

  final List<ClienteCrm> clientes;
  final String? seleccionadoId;
  final ValueChanged<String> onCambiar;

  static const double _ancho = 300;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: _ancho,
      child: DropdownButtonFormField<String>(
        key: ValueKey(seleccionadoId),
        initialValue: seleccionadoId,
        isExpanded: true,
        decoration: const InputDecoration(
          labelText: 'Escribir como',
          prefixIcon: Icon(Icons.person_outline_rounded),
          isDense: true,
        ),
        items: [
          for (final cliente in clientes)
            DropdownMenuItem(
              value: cliente.id,
              child: Text(cliente.nombre, overflow: TextOverflow.ellipsis),
            ),
        ],
        onChanged: (id) {
          if (id != null) onCambiar(id);
        },
      ),
    );
  }
}

/// Dice quién respondió: la IA o el respaldo por reglas (sin llave o sin
/// cuota). Así el dueño entiende por qué una respuesta suena más simple.
class _MotorPill extends StatelessWidget {
  const _MotorPill({required this.conIa});

  final bool conIa;

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: conIa
          ? 'Respondió el modelo de IA'
          : 'Respondió el motor de reglas (sin IA): funciona aunque no haya '
                'llave de IA o se acabe la cuota gratuita',
      child: MetaPill(
        icon: conIa ? Icons.auto_awesome_rounded : Icons.rule_rounded,
        label: conIa ? 'Respondió la IA' : 'Respondió el motor de reglas',
      ),
    );
  }
}

class _CabeceraChat extends StatelessWidget {
  const _CabeceraChat({required this.cliente, required this.terminos});

  final ClienteCrm? cliente;
  final Terminos terminos;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(
        horizontal: LavaderoSpacing.lg,
        vertical: LavaderoSpacing.md,
      ),
      child: Row(
        children: [
          IconBadge(icon: terminos.iconoMarca),
          const SizedBox(width: LavaderoSpacing.smd),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'Asistente ${terminos.delNegocio}',
                  style: theme.textTheme.titleMedium,
                ),
                Text(
                  cliente == null
                      ? 'Elige un cliente para empezar'
                      : 'Conversando como ${cliente!.nombre}',
                  style: theme.textTheme.bodySmall?.copyWith(
                    color: theme.colorScheme.onSurfaceVariant,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _Bienvenida extends StatelessWidget {
  const _Bienvenida({
    required this.sugerencias,
    required this.habilitado,
    required this.onElegir,
  });

  final List<String> sugerencias;
  final bool habilitado;
  final ValueChanged<String> onElegir;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return SingleChildScrollView(
      padding: const EdgeInsets.all(LavaderoSpacing.xl),
      child: Column(
        children: [
          EmptyState(
            icon: Icons.chat_bubble_outline_rounded,
            title: 'Prueba tu asistente de WhatsApp',
            message:
                'Escribe como si fueras el cliente. El asistente da precios, '
                'busca horarios libres y agenda o cancela reservas de verdad.',
          ),
          const SizedBox(height: LavaderoSpacing.md),
          Text('Prueba con:', style: theme.textTheme.labelLarge),
          const SizedBox(height: LavaderoSpacing.sm),
          Wrap(
            alignment: WrapAlignment.center,
            spacing: LavaderoSpacing.sm,
            runSpacing: LavaderoSpacing.sm,
            children: [
              for (final s in sugerencias)
                ActionChip(
                  label: Text(s),
                  onPressed: habilitado ? () => onElegir(s) : null,
                ),
            ],
          ),
        ],
      ),
    );
  }
}

class _Burbuja extends StatelessWidget {
  const _Burbuja({required this.mensaje});

  final MensajeAsistente mensaje;

  /// Las burbujas no pasan del 70 % del chat, como en WhatsApp.
  static const double _anchoRelativo = 0.7;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final delCliente = mensaje.esDelCliente;
    final scheme = theme.colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: LavaderoSpacing.sm),
      child: Align(
        alignment: delCliente ? Alignment.centerRight : Alignment.centerLeft,
        child: LayoutBuilder(
          builder: (context, constraints) => ConstrainedBox(
            constraints: BoxConstraints(
              maxWidth: constraints.maxWidth * _anchoRelativo,
            ),
            child: DecoratedBox(
              decoration: BoxDecoration(
                color: delCliente
                    ? scheme.primaryContainer
                    : scheme.surfaceContainerHighest,
                borderRadius: BorderRadius.only(
                  topLeft: const Radius.circular(LavaderoRadii.md),
                  topRight: const Radius.circular(LavaderoRadii.md),
                  bottomLeft: Radius.circular(
                    delCliente ? LavaderoRadii.md : LavaderoRadii.xs,
                  ),
                  bottomRight: Radius.circular(
                    delCliente ? LavaderoRadii.xs : LavaderoRadii.md,
                  ),
                ),
              ),
              child: Padding(
                padding: const EdgeInsets.symmetric(
                  horizontal: LavaderoSpacing.md,
                  vertical: LavaderoSpacing.smd,
                ),
                child: SelectableText(
                  mensaje.texto,
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: delCliente
                        ? scheme.onPrimaryContainer
                        : scheme.onSurface,
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Escribiendo extends StatelessWidget {
  const _Escribiendo();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Semantics(
      liveRegion: true,
      label: 'El asistente está escribiendo',
      child: Align(
        alignment: Alignment.centerLeft,
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: LavaderoSpacing.sm),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              const InlineSpinner(),
              const SizedBox(width: LavaderoSpacing.sm),
              Text(
                'Escribiendo…',
                style: theme.textTheme.bodySmall?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _CajaTexto extends StatelessWidget {
  const _CajaTexto({
    required this.controller,
    required this.habilitado,
    required this.onEnviar,
  });

  final TextEditingController controller;
  final bool habilitado;
  final VoidCallback onEnviar;

  /// Igual al límite del servidor (AsistenteLimites.MENSAJE_MAX).
  static const int _maxCaracteres = 500;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(LavaderoSpacing.md),
      child: Row(
        children: [
          Expanded(
            child: TextField(
              controller: controller,
              enabled: habilitado,
              maxLength: _maxCaracteres,
              minLines: 1,
              maxLines: 4,
              textInputAction: TextInputAction.send,
              onSubmitted: (_) => onEnviar(),
              decoration: const InputDecoration(
                hintText: 'Escribe un mensaje…',
                counterText: '',
                isDense: true,
              ),
            ),
          ),
          const SizedBox(width: LavaderoSpacing.sm),
          IconButton.filled(
            tooltip: 'Enviar',
            onPressed: habilitado ? onEnviar : null,
            icon: const Icon(Icons.send_rounded),
          ),
        ],
      ),
    );
  }
}
