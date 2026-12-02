import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import 'application/contacto_whatsapp_controller.dart';

import '../../../app/di/terminos_provider.dart';

/// Abre la hoja con el celular del cliente y el interruptor de consentimiento
/// para avisos de su reserva por WhatsApp (spec 015, fase 2). Devuelve `true`
/// si guardó cambios.
Future<bool> abrirContactoWhatsapp(BuildContext context) async {
  final guardado = await showModalBottomSheet<ContactoCliente>(
    context: context,
    isScrollControlled: true,
    showDragHandle: true,
    builder: (context) => const ContactoWhatsappSheet(),
  );
  if (guardado != null && context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          guardado.aceptaWhatsapp
              ? 'Te avisaremos por WhatsApp sobre tus reservas'
              : 'Ya no recibirás avisos por WhatsApp',
        ),
      ),
    );
  }
  return guardado != null;
}

class ContactoWhatsappSheet extends ConsumerStatefulWidget {
  const ContactoWhatsappSheet({super.key});

  @override
  ConsumerState<ContactoWhatsappSheet> createState() =>
      _ContactoWhatsappSheetState();
}

class _ContactoWhatsappSheetState extends ConsumerState<ContactoWhatsappSheet> {
  final _formKey = GlobalKey<FormState>();
  final _telefono = TextEditingController();
  bool _acepta = false;
  bool _inicializado = false;
  bool _isSaving = false;
  String? _errorMessage;

  @override
  void dispose() {
    _telefono.dispose();
    super.dispose();
  }

  /// Copia el dato del backend al formulario una sola vez, cuando llega.
  void _inicializarSiLlego(ContactoCliente? contacto) {
    if (_inicializado || contacto == null) return;
    _inicializado = true;
    _telefono.text = contacto.telefono ?? '';
    _acepta = contacto.aceptaWhatsapp;
  }

  Future<void> _guardar() async {
    if (_isSaving || !_formKey.currentState!.validate()) return;
    setState(() {
      _isSaving = true;
      _errorMessage = null;
    });
    try {
      final contacto = await ref
          .read(contactoWhatsappControllerProvider.notifier)
          .guardar(telefono: _telefono.text, aceptaWhatsapp: _acepta);
      if (mounted) Navigator.of(context).pop(contacto);
    } on ApiException catch (e) {
      if (mounted) setState(() => _errorMessage = e.message);
    } finally {
      if (mounted) setState(() => _isSaving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final t = ref.watch(terminosProvider);
    final state = ref.watch(contactoWhatsappControllerProvider);
    _inicializarSiLlego(state.contacto);
    final cargando = state.isLoading && state.contacto == null;

    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(
            LavaderoSpacing.lg,
            0,
            LavaderoSpacing.lg,
            LavaderoSpacing.lg,
          ),
          child: Form(
            key: _formKey,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text('Avisos por WhatsApp', style: theme.textTheme.titleLarge),
                const SizedBox(height: LavaderoSpacing.xxs),
                Text(
                  'Tu celular solo lo usa ${t.elNegocio} para avisarte de tus '
                  'reservas.',
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: theme.colorScheme.onSurfaceVariant,
                  ),
                ),
                const SizedBox(height: LavaderoSpacing.lg),
                if (cargando)
                  const SkeletonList.inline(itemCount: 2)
                else if (state.contacto == null && state.errorMessage != null)
                  ErrorBanner(
                    message: state.errorMessage!,
                    onRetry: ref
                        .read(contactoWhatsappControllerProvider.notifier)
                        .cargar,
                  )
                else ...[
                  TextFormField(
                    controller: _telefono,
                    keyboardType: TextInputType.phone,
                    autofillHints: const [AutofillHints.telephoneNumber],
                    inputFormatters: [
                      FilteringTextInputFormatter.allow(RegExp(r'[0-9 +()\-]')),
                      LengthLimitingTextInputFormatter(20),
                    ],
                    decoration: const InputDecoration(
                      labelText: 'Celular',
                      hintText: '300 123 4567',
                      prefixIcon: Icon(Icons.phone_outlined),
                    ),
                    validator: (value) => ContactoCliente.validarTelefono(
                      value,
                      obligatorio: _acepta,
                    ),
                  ),
                  const SizedBox(height: LavaderoSpacing.md),
                  SwitchListTile(
                    contentPadding: EdgeInsets.zero,
                    value: _acepta,
                    onChanged: _isSaving
                        ? null
                        : (value) => setState(() => _acepta = value),
                    title: const Text(
                      'Acepto recibir avisos de mi reserva por WhatsApp',
                    ),
                    subtitle: Text(
                      'Te escribiremos solo sobre tus reservas: el recordatorio '
                      'de tu cita y el aviso de ${t.avisoListo}. No '
                      'enviamos publicidad. Puedes retirar este permiso cuando '
                      'quieras.',
                    ),
                  ),
                  if (_errorMessage != null) ...[
                    const SizedBox(height: LavaderoSpacing.md),
                    ErrorBanner(
                      message: _errorMessage!,
                      onDismiss: () => setState(() => _errorMessage = null),
                    ),
                  ],
                  const SizedBox(height: LavaderoSpacing.lg),
                  LoadingButton(
                    onPressed: _guardar,
                    isLoading: _isSaving,
                    icon: Icons.check_rounded,
                    child: const Text('Guardar'),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
