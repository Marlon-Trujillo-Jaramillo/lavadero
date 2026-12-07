import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import 'application/conocimiento_controller.dart';

// Los mismos límites que valida el backend (spec 029).
const _maxTitulo = 120;
const _maxContenido = 8000;
const _maxPregunta = 500;

class ConocimientoTab extends ConsumerStatefulWidget {
  const ConocimientoTab({super.key});

  @override
  ConsumerState<ConocimientoTab> createState() => _ConocimientoTabState();
}

class _ConocimientoTabState extends ConsumerState<ConocimientoTab> {
  final _pregunta = TextEditingController();
  final _probeFormKey = GlobalKey<FormState>();

  @override
  void dispose() {
    _pregunta.dispose();
    super.dispose();
  }

  void _nuevoDocumento() {
    showDialog<void>(
      context: context,
      builder: (context) => const _DocumentoDialog(),
    );
  }

  void _editarDocumento(DocumentoConocimiento documento) {
    showDialog<void>(
      context: context,
      builder: (context) => _DocumentoDialog(documento: documento),
    );
  }

  Future<void> _eliminarDocumento(DocumentoConocimiento documento) async {
    final confirmado = await ConfirmDialog.show(
      context,
      title: 'Eliminar documento',
      message:
          'Se eliminará “${documento.titulo}”. El asistente dejará de usarlo. '
          'Esta acción no se puede deshacer.',
      confirmLabel: 'Eliminar',
      destructive: true,
    );
    if (confirmado) {
      await ref
          .read(conocimientoControllerProvider.notifier)
          .eliminar(documento.id);
    }
  }

  void _probar() {
    if (!(_probeFormKey.currentState?.validate() ?? false)) return;
    ref.read(conocimientoControllerProvider.notifier).probar(_pregunta.text);
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(conocimientoControllerProvider);
    final theme = Theme.of(context);
    return SingleChildScrollView(
      padding: const EdgeInsets.only(bottom: LavaderoSpacing.xl),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Lo que escribas aquí lo usa el asistente para responder preguntas '
            'de tus clientes, y cita de qué documento sacó la respuesta.',
            style: theme.textTheme.bodyMedium?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: LavaderoSpacing.md),
          Align(
            alignment: Alignment.centerRight,
            child: FilledButton.icon(
              onPressed: _nuevoDocumento,
              icon: const Icon(Icons.add_rounded, size: LavaderoSizes.iconMd),
              label: const Text('Nuevo documento'),
            ),
          ),
          if (state.loadErrorMessage != null) ...[
            const SizedBox(height: LavaderoSpacing.md),
            ErrorBanner(
              message: state.loadErrorMessage!,
              onRetry: ref.read(conocimientoControllerProvider.notifier).cargar,
            ),
          ],
          if (state.deleteErrorMessage != null) ...[
            const SizedBox(height: LavaderoSpacing.md),
            ErrorBanner(message: state.deleteErrorMessage!),
          ],
          if (state.probeErrorMessage != null) ...[
            const SizedBox(height: LavaderoSpacing.md),
            ErrorBanner(message: state.probeErrorMessage!),
          ],
          const SizedBox(height: LavaderoSpacing.lg),
          LayoutBuilder(
            builder: (context, constraints) {
              final documentos = _DocumentosSection(
                state: state,
                onNuevo: _nuevoDocumento,
                onEditar: _editarDocumento,
                onEliminar: _eliminarDocumento,
              );
              final prueba = _PruebaSection(
                state: state,
                formKey: _probeFormKey,
                pregunta: _pregunta,
                onProbar: _probar,
              );
              if (constraints.maxWidth < LavaderoBreakpoints.compact) {
                return Column(
                  children: [
                    documentos,
                    const SizedBox(height: LavaderoSpacing.lg),
                    prueba,
                  ],
                );
              }
              return Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(flex: 3, child: documentos),
                  const SizedBox(width: LavaderoSpacing.lg),
                  Expanded(flex: 2, child: prueba),
                ],
              );
            },
          ),
        ],
      ),
    );
  }
}

class _DocumentosSection extends StatelessWidget {
  const _DocumentosSection({
    required this.state,
    required this.onNuevo,
    required this.onEditar,
    required this.onEliminar,
  });

  final ConocimientoState state;
  final VoidCallback onNuevo;
  final ValueChanged<DocumentoConocimiento> onEditar;
  final ValueChanged<DocumentoConocimiento> onEliminar;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Documentos', style: theme.textTheme.titleMedium),
        const SizedBox(height: LavaderoSpacing.md),
        if (state.isLoading && state.documentos.isEmpty)
          const LavaderoCard(child: SkeletonList.inline())
        else if (state.cargaExitosa && state.documentos.isEmpty)
          LavaderoCard(
            padding: EdgeInsets.zero,
            child: EmptyState(
              icon: Icons.menu_book_outlined,
              title: 'Aún no tienes documentos',
              message: 'Agrega políticas, preguntas frecuentes y cuidados.',
              actionLabel: 'Crear el primero',
              onAction: onNuevo,
              minHeight: LavaderoSizes.emptyStateMinHeight,
            ),
          )
        else
          Column(
            children: [
              for (var i = 0; i < state.documentos.length; i++) ...[
                if (i > 0) const SizedBox(height: LavaderoSpacing.md),
                _DocumentoCard(
                  documento: state.documentos[i],
                  // Mientras borra o recarga, no se puede tocar otra vez.
                  onEditar: state.isLoading
                      ? null
                      : () => onEditar(state.documentos[i]),
                  onEliminar: state.isLoading
                      ? null
                      : () => onEliminar(state.documentos[i]),
                ),
              ],
            ],
          ),
      ],
    );
  }
}

class _DocumentoCard extends StatelessWidget {
  const _DocumentoCard({
    required this.documento,
    required this.onEditar,
    required this.onEliminar,
  });

  final DocumentoConocimiento documento;
  final VoidCallback? onEditar;
  final VoidCallback? onEliminar;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final secundario = theme.textTheme.bodySmall?.copyWith(
      color: scheme.onSurfaceVariant,
    );
    return LavaderoCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Text(
                  documento.titulo,
                  style: theme.textTheme.titleSmall,
                ),
              ),
              IconButton(
                tooltip: 'Editar documento',
                onPressed: onEditar,
                icon: const Icon(Icons.edit_outlined),
              ),
              IconButton(
                tooltip: 'Eliminar documento',
                onPressed: onEliminar,
                icon: const Icon(Icons.delete_outline_rounded),
              ),
            ],
          ),
          Wrap(
            spacing: LavaderoSpacing.sm,
            runSpacing: LavaderoSpacing.xs,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(documento.categoria.label, style: secundario),
              StatusBadge(
                label: documento.activo ? 'Activo' : 'Inactivo',
                color: documento.activo
                    ? IdentidadVisual.of(context).exito
                    : scheme.outline,
              ),
            ],
          ),
          if (documento.activo && documento.fragmentosSinVector > 0) ...[
            const SizedBox(height: LavaderoSpacing.sm),
            Text(
              'Se busca solo por palabras hasta que el servicio de IA esté '
              'encendido',
              style: secundario,
            ),
          ],
        ],
      ),
    );
  }
}

class _PruebaSection extends StatelessWidget {
  const _PruebaSection({
    required this.state,
    required this.formKey,
    required this.pregunta,
    required this.onProbar,
  });

  final ConocimientoState state;
  final GlobalKey<FormState> formKey;
  final TextEditingController pregunta;
  final VoidCallback onProbar;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Probar una pregunta', style: theme.textTheme.titleMedium),
        const SizedBox(height: LavaderoSpacing.md),
        LavaderoCard(
          child: Form(
            key: formKey,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                TextFormField(
                  controller: pregunta,
                  minLines: 1,
                  maxLines: 3,
                  maxLength: _maxPregunta,
                  decoration: const InputDecoration(
                    labelText: 'Pregunta',
                    hintText: '¿Cuánto dura el pulido?',
                  ),
                  validator: (value) {
                    final limpia = (value ?? '').trim();
                    if (limpia.isEmpty) return 'La pregunta es obligatoria';
                    if (limpia.length > _maxPregunta) {
                      return 'La pregunta admite hasta $_maxPregunta caracteres';
                    }
                    return null;
                  },
                  onFieldSubmitted: (_) => onProbar(),
                ),
                const SizedBox(height: LavaderoSpacing.sm),
                Align(
                  alignment: Alignment.centerRight,
                  child: LoadingButton(
                    onPressed: onProbar,
                    isLoading: state.isProbing,
                    icon: Icons.search_rounded,
                    child: const Text('Probar'),
                  ),
                ),
                if (state.pruebaRealizada &&
                    state.fragmentos.isEmpty &&
                    !state.isProbing) ...[
                  const SizedBox(height: LavaderoSpacing.lg),
                  Text(
                    'El asistente respondería que no tiene esa información.',
                    style: theme.textTheme.bodyMedium,
                  ),
                ],
                if (state.fragmentos.isNotEmpty) ...[
                  const SizedBox(height: LavaderoSpacing.md),
                  for (var i = 0; i < state.fragmentos.length; i++) ...[
                    if (i > 0) const Divider(),
                    _FragmentoResult(fragmento: state.fragmentos[i]),
                  ],
                ],
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _FragmentoResult extends StatelessWidget {
  const _FragmentoResult({required this.fragmento});

  final FragmentoEncontrado fragmento;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: LavaderoSpacing.sm),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Wrap(
            spacing: LavaderoSpacing.sm,
            runSpacing: LavaderoSpacing.xs,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(fragmento.titulo, style: theme.textTheme.titleSmall),
              StatusBadge(
                label: fragmento.encontradoPor.label,
                color: theme.colorScheme.primary,
              ),
            ],
          ),
          const SizedBox(height: LavaderoSpacing.xs),
          Text(fragmento.texto, style: theme.textTheme.bodyMedium),
        ],
      ),
    );
  }
}

class _DocumentoDialog extends ConsumerStatefulWidget {
  const _DocumentoDialog({this.documento});

  final DocumentoConocimiento? documento;

  @override
  ConsumerState<_DocumentoDialog> createState() => _DocumentoDialogState();
}

class _DocumentoDialogState extends ConsumerState<_DocumentoDialog> {
  final _formKey = GlobalKey<FormState>();
  late final _titulo = TextEditingController(
    text: widget.documento?.titulo ?? '',
  );
  late final _contenido = TextEditingController(
    text: widget.documento?.contenido ?? '',
  );
  late CategoriaConocimiento _categoria =
      widget.documento?.categoria ?? CategoriaConocimiento.politica;
  late bool _activo = widget.documento?.activo ?? true;
  bool _isLoading = false;
  String? _errorMessage;

  @override
  void dispose() {
    _titulo.dispose();
    _contenido.dispose();
    super.dispose();
  }

  Future<void> _guardar() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });
    try {
      await ref
          .read(conocimientoControllerProvider.notifier)
          .guardar(
            id: widget.documento?.id,
            titulo: _titulo.text,
            categoria: _categoria,
            contenido: _contenido.text,
            activo: _activo,
          );
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (mounted) setState(() => _errorMessage = e.message);
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  String? _validarTitulo(String? value) {
    final limpio = (value ?? '').trim();
    if (limpio.isEmpty) return 'El título es obligatorio';
    if (limpio.length > _maxTitulo) {
      return 'El título admite hasta $_maxTitulo caracteres';
    }
    return null;
  }

  String? _validarContenido(String? value) {
    final limpio = (value ?? '').trim();
    if (limpio.isEmpty) return 'El contenido es obligatorio';
    if (limpio.length > _maxContenido) {
      return 'El contenido admite hasta 8.000 caracteres';
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final editando = widget.documento != null;
    return LavaderoFormDialog(
      title: editando ? 'Editar documento' : 'Nuevo documento',
      subtitle: 'Escribe la información tal como debe usarla el asistente.',
      icon: Icons.menu_book_outlined,
      formKey: _formKey,
      isLoading: _isLoading,
      onSubmit: _guardar,
      submitLabel: editando ? 'Guardar cambios' : 'Crear documento',
      errorMessage: _errorMessage,
      onDismissError: () => setState(() => _errorMessage = null),
      fields: [
        TextFormField(
          controller: _titulo,
          autofocus: true,
          maxLength: _maxTitulo,
          textCapitalization: TextCapitalization.sentences,
          decoration: const InputDecoration(labelText: 'Título'),
          validator: _validarTitulo,
        ),
        DropdownButtonFormField<CategoriaConocimiento>(
          initialValue: _categoria,
          decoration: const InputDecoration(labelText: 'Categoría'),
          items: [
            for (final categoria in CategoriaConocimiento.values)
              DropdownMenuItem(value: categoria, child: Text(categoria.label)),
          ],
          onChanged: (categoria) {
            if (categoria != null) {
              setState(() => _categoria = categoria);
            }
          },
        ),
        TextFormField(
          controller: _contenido,
          minLines: 6,
          maxLines: 10,
          maxLength: _maxContenido,
          textCapitalization: TextCapitalization.sentences,
          onChanged: (_) => setState(() {}),
          decoration: InputDecoration(
            labelText: 'Contenido',
            alignLabelWithHint: true,
            counterText: '${_contenido.text.length} / $_maxContenido',
          ),
          validator: _validarContenido,
        ),
        if (editando)
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text('Activo'),
            value: _activo,
            onChanged: _isLoading
                ? null
                : (activo) => setState(() => _activo = activo),
          ),
      ],
    );
  }
}
