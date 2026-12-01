import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:url_launcher/url_launcher.dart';

import '../shared/widgets/admin_page.dart';
import 'application/facturacion_controller.dart';

/// Facturación electrónica: servicios completados por facturar y facturas
/// emitidas, con su estado ante la DIAN. En la demo el proveedor es simulado y
/// la pantalla lo dice en todo momento.
class InvoicingScreen extends ConsumerWidget {
  const InvoicingScreen({super.key});

  void _abrirDatos(BuildContext context, DatosFiscales? actuales) {
    showDialog<void>(
      context: context,
      builder: (_) => _DatosFiscalesDialog(actuales: actuales),
    );
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final state = ref.watch(facturacionControllerProvider);
    final controller = ref.read(facturacionControllerProvider.notifier);
    final puedeConfigurar = ref.watch(puedeConfigurarFacturacionProvider);
    final datos = state.estado?.datos;

    return AdminPage(
      toolbar: PageToolbar(
        leading: Wrap(
          spacing: LavaderoSpacing.sm,
          runSpacing: LavaderoSpacing.sm,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (datos != null)
              MetaPill(
                icon: Icons.tag_rounded,
                label:
                    'Próxima: ${datos.prefijo}${datos.siguienteNumero} · '
                    'quedan ${datos.numerosDisponibles}',
              ),
            if (state.estado?.simulado ?? false)
              const Tooltip(
                message:
                    'Las facturas se simulan: no se envían a la DIAN. Con un '
                    'proveedor real se activa el envío.',
                child: MetaPill(
                  icon: Icons.science_outlined,
                  label: 'Modo de prueba',
                  color: LavaderoColors.warning,
                ),
              ),
          ],
        ),
        actions: [
          if (puedeConfigurar && datos != null)
            OutlinedButton.icon(
              onPressed: () => _abrirDatos(context, datos),
              icon: const Icon(Icons.badge_outlined),
              label: const Text('Datos de facturación'),
            ),
        ],
      ),
      banner: state.errorMessage == null
          ? null
          : ErrorBanner(
              message: state.errorMessage!,
              onRetry: controller.cargar,
            ),
      body: switch (state) {
        FacturacionState(isLoading: true, estado: null) => const Center(
          child: InlineSpinner(),
        ),
        FacturacionState(configurada: false) => EmptyState(
          icon: Icons.receipt_long_outlined,
          title: 'Configura la facturación electrónica',
          message: puedeConfigurar
              ? 'Agrega el NIT, la razón social y la resolución de numeración '
                    'de la DIAN para facturar cada servicio al completarlo.'
              : 'El dueño del lavadero debe configurar los datos de '
                    'facturación.',
          actionLabel: puedeConfigurar ? 'Configurar' : null,
          onAction: puedeConfigurar ? () => _abrirDatos(context, null) : null,
        ),
        _ => ListView(
          padding: const EdgeInsets.only(bottom: LavaderoSpacing.xl),
          children: [
            _PorFacturar(
              reservas: state.porFacturar,
              facturando: state.facturando,
              onFacturar: controller.facturar,
            ),
            const SizedBox(height: LavaderoSpacing.lg),
            _Emitidas(
              facturas: state.facturas,
              facturando: state.facturando,
              onReintentar: controller.facturar,
            ),
          ],
        ),
      },
    );
  }
}

class _Seccion extends StatelessWidget {
  const _Seccion({
    required this.titulo,
    required this.subtitulo,
    required this.child,
  });

  final String titulo;
  final String subtitulo;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(titulo, style: theme.textTheme.titleMedium),
        Text(
          subtitulo,
          style: theme.textTheme.bodySmall?.copyWith(
            color: theme.colorScheme.onSurfaceVariant,
          ),
        ),
        const SizedBox(height: LavaderoSpacing.sm),
        LavaderoCard(padding: EdgeInsets.zero, child: child),
      ],
    );
  }
}

class _PorFacturar extends StatefulWidget {
  const _PorFacturar({
    required this.reservas,
    required this.facturando,
    required this.onFacturar,
  });

  final List<ReservaPorFacturar> reservas;
  final Set<String> facturando;
  final ValueChanged<String> onFacturar;

  @override
  State<_PorFacturar> createState() => _PorFacturarState();
}

class _PorFacturarState extends State<_PorFacturar> {
  /// Sin esto, decenas de servicios empujan "Facturas emitidas" fuera de la
  /// vista: se muestran los más recientes y el resto a pedido.
  static const _visibles = 5;
  bool _verTodos = false;

  @override
  Widget build(BuildContext context) {
    final reservas = widget.reservas;
    final mostradas = _verTodos ? reservas : reservas.take(_visibles).toList();
    final ocultas = reservas.length - mostradas.length;
    return _Seccion(
      titulo: reservas.isEmpty
          ? 'Por facturar'
          : 'Por facturar (${reservas.length})',
      subtitulo: 'Servicios completados en los últimos 30 días',
      child: reservas.isEmpty
          ? const EmptyState(
              icon: Icons.task_alt_rounded,
              title: 'Todo facturado',
              message: 'Cuando completes un servicio aparecerá aquí.',
            )
          : Column(
              children: [
                for (final (i, r) in mostradas.indexed) ...[
                  if (i > 0) const Divider(height: LavaderoSizes.hairline),
                  _Fila(
                    icono: Icons.local_car_wash_outlined,
                    titulo: r.servicio,
                    detalle: [
                      Formato.fechaHora(r.fecha),
                      if (r.cliente != null) r.cliente!,
                    ].join(' · '),
                    monto: Formato.moneda(r.precio, r.moneda),
                    accion: LoadingButton(
                      isLoading: widget.facturando.contains(r.reservaId),
                      onPressed: () => widget.onFacturar(r.reservaId),
                      icon: Icons.receipt_long_rounded,
                      child: const Text('Facturar'),
                    ),
                  ),
                ],
                if (ocultas > 0 ||
                    _verTodos && reservas.length > _visibles) ...[
                  const Divider(height: LavaderoSizes.hairline),
                  TextButton.icon(
                    onPressed: () => setState(() => _verTodos = !_verTodos),
                    icon: Icon(
                      _verTodos
                          ? Icons.expand_less_rounded
                          : Icons.expand_more_rounded,
                    ),
                    label: Text(
                      _verTodos ? 'Ver menos' : 'Ver todos ($ocultas más)',
                    ),
                  ),
                ],
              ],
            ),
    );
  }
}

class _Emitidas extends StatelessWidget {
  const _Emitidas({
    required this.facturas,
    required this.facturando,
    required this.onReintentar,
  });

  final List<Factura> facturas;
  final Set<String> facturando;
  final ValueChanged<String> onReintentar;

  static Color _color(EstadoFactura estado) => switch (estado) {
    EstadoFactura.aceptada => LavaderoColors.success,
    EstadoFactura.rechazada || EstadoFactura.errorEnvio => LavaderoColors.error,
    EstadoFactura.enProceso ||
    EstadoFactura.pendiente => LavaderoColors.warning,
  };

  @override
  Widget build(BuildContext context) {
    return _Seccion(
      titulo: 'Facturas emitidas',
      subtitulo: 'Las más recientes primero',
      child: facturas.isEmpty
          ? const EmptyState(
              icon: Icons.receipt_long_outlined,
              title: 'Aún no hay facturas',
              message: 'Factura un servicio de la lista de arriba.',
            )
          : Column(
              children: [
                for (final (i, f) in facturas.indexed) ...[
                  if (i > 0) const Divider(height: LavaderoSizes.hairline),
                  _Fila(
                    icono: Icons.receipt_rounded,
                    titulo: 'Factura ${f.numero}',
                    detalle: [
                      Formato.fechaHora(f.creadaEn),
                      'IVA ${Formato.moneda(f.iva, f.moneda)}',
                      if (f.motivo != null) f.motivo!,
                    ].join(' · '),
                    monto: Formato.moneda(f.total, f.moneda),
                    badge: StatusBadge(
                      label: f.estado.label,
                      color: _color(f.estado),
                    ),
                    accion: f.estado.reintentable
                        ? LoadingButton(
                            isLoading: facturando.contains(f.reservaId),
                            onPressed: () => onReintentar(f.reservaId),
                            icon: Icons.refresh_rounded,
                            child: const Text('Reintentar'),
                          )
                        : _AccionesAceptada(factura: f),
                  ),
                ],
              ],
            ),
    );
  }
}

/// Copiar el CUFE y, si el proveedor generó PDF, abrirlo.
class _AccionesAceptada extends StatelessWidget {
  const _AccionesAceptada({required this.factura});

  final Factura factura;

  @override
  Widget build(BuildContext context) {
    final cufe = factura.cufe;
    final pdf = factura.pdfUrl;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (cufe != null)
          IconButton(
            tooltip: 'Copiar CUFE',
            icon: const Icon(Icons.copy_rounded),
            onPressed: () async {
              await Clipboard.setData(ClipboardData(text: cufe));
              if (context.mounted) {
                ScaffoldMessenger.of(
                  context,
                ).showSnackBar(const SnackBar(content: Text('CUFE copiado')));
              }
            },
          ),
        if (pdf != null)
          IconButton(
            tooltip: 'Ver PDF',
            icon: const Icon(Icons.picture_as_pdf_outlined),
            onPressed: () => launchUrl(Uri.parse(pdf)),
          ),
      ],
    );
  }
}

class _Fila extends StatelessWidget {
  const _Fila({
    required this.icono,
    required this.titulo,
    required this.detalle,
    required this.monto,
    required this.accion,
    this.badge,
  });

  final IconData icono;
  final String titulo;
  final String detalle;
  final String monto;
  final Widget accion;
  final Widget? badge;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(
        horizontal: LavaderoSpacing.md,
        vertical: LavaderoSpacing.smd,
      ),
      child: Row(
        children: [
          IconBadge(icon: icono, size: LavaderoSizes.avatarSm),
          const SizedBox(width: LavaderoSpacing.smd),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        titulo,
                        style: theme.textTheme.titleSmall,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    if (badge != null) ...[
                      const SizedBox(width: LavaderoSpacing.sm),
                      badge!,
                    ],
                  ],
                ),
                Text(
                  detalle,
                  style: theme.textTheme.bodySmall?.copyWith(
                    color: theme.colorScheme.onSurfaceVariant,
                  ),
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          const SizedBox(width: LavaderoSpacing.md),
          Text(monto, style: theme.textTheme.titleSmall),
          const SizedBox(width: LavaderoSpacing.md),
          accion,
        ],
      ),
    );
  }
}

class _DatosFiscalesDialog extends ConsumerStatefulWidget {
  const _DatosFiscalesDialog({required this.actuales});

  final DatosFiscales? actuales;

  @override
  ConsumerState<_DatosFiscalesDialog> createState() =>
      _DatosFiscalesDialogState();
}

class _DatosFiscalesDialogState extends ConsumerState<_DatosFiscalesDialog> {
  final _formKey = GlobalKey<FormState>();
  late final _nit = TextEditingController(text: widget.actuales?.nit);
  late final _razon = TextEditingController(text: widget.actuales?.razonSocial);
  late final _resolucion = TextEditingController(
    text: widget.actuales?.resolucion,
  );
  late final _prefijo = TextEditingController(text: widget.actuales?.prefijo);
  late final _desde = TextEditingController(
    text: widget.actuales?.rangoDesde.toString() ?? '1',
  );
  late final _hasta = TextEditingController(
    text: widget.actuales?.rangoHasta.toString(),
  );
  late final _iva = TextEditingController(
    text: _textoIva(widget.actuales?.porcentajeIva ?? 19),
  );
  bool _isLoading = false;
  String? _errorMessage;

  static String _textoIva(double v) =>
      v == v.roundToDouble() ? v.toInt().toString() : v.toString();

  @override
  void dispose() {
    for (final c in [
      _nit,
      _razon,
      _resolucion,
      _prefijo,
      _desde,
      _hasta,
      _iva,
    ]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _guardar() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });
    try {
      await ref
          .read(facturacionControllerProvider.notifier)
          .guardarDatos(
            nit: _nit.text,
            razonSocial: _razon.text,
            resolucion: _resolucion.text,
            prefijo: _prefijo.text,
            rangoDesde: int.parse(_desde.text.trim()),
            rangoHasta: int.parse(_hasta.text.trim()),
            porcentajeIva: double.parse(_iva.text.trim().replaceAll(',', '.')),
          );
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (mounted) setState(() => _errorMessage = e.message);
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  String? _requerido(String? v, String campo) =>
      (v == null || v.trim().isEmpty) ? '$campo es obligatorio' : null;

  String? _entero(String? v) {
    final n = int.tryParse(v?.trim() ?? '');
    return n == null || n < 1 ? 'Número inválido' : null;
  }

  @override
  Widget build(BuildContext context) {
    return LavaderoFormDialog(
      title: 'Datos de facturación',
      subtitle:
          'Están en tu RUT y en la resolución de numeración que te dio la '
          'DIAN.',
      icon: Icons.badge_rounded,
      formKey: _formKey,
      isLoading: _isLoading,
      onSubmit: _guardar,
      errorMessage: _errorMessage,
      onDismissError: () => setState(() => _errorMessage = null),
      fields: [
        TextFormField(
          controller: _nit,
          maxLength: 20,
          decoration: const InputDecoration(
            labelText: 'NIT',
            hintText: 'ej. 900123456-7',
            prefixIcon: Icon(Icons.numbers_rounded),
          ),
          validator: (v) => _requerido(v, 'El NIT'),
        ),
        TextFormField(
          controller: _razon,
          maxLength: 120,
          textCapitalization: TextCapitalization.words,
          decoration: const InputDecoration(
            labelText: 'Razón social',
            prefixIcon: Icon(Icons.storefront_outlined),
          ),
          validator: (v) => _requerido(v, 'La razón social'),
        ),
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              flex: 2,
              child: TextFormField(
                controller: _resolucion,
                maxLength: 30,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(
                  labelText: 'Resolución DIAN',
                  prefixIcon: Icon(Icons.description_outlined),
                ),
                validator: (v) => _requerido(v, 'La resolución'),
              ),
            ),
            const SizedBox(width: LavaderoSpacing.md),
            Expanded(
              child: TextFormField(
                controller: _prefijo,
                maxLength: 4,
                textCapitalization: TextCapitalization.characters,
                decoration: const InputDecoration(labelText: 'Prefijo'),
                validator: (v) => _requerido(v, 'El prefijo'),
              ),
            ),
          ],
        ),
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: TextFormField(
                controller: _desde,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Desde el número'),
                validator: _entero,
              ),
            ),
            const SizedBox(width: LavaderoSpacing.md),
            Expanded(
              child: TextFormField(
                controller: _hasta,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Hasta el número'),
                validator: _entero,
              ),
            ),
            const SizedBox(width: LavaderoSpacing.md),
            Expanded(
              child: TextFormField(
                controller: _iva,
                keyboardType: const TextInputType.numberWithOptions(
                  decimal: true,
                ),
                decoration: const InputDecoration(
                  labelText: 'IVA %',
                  helperText: 'Incluido en tus precios',
                ),
                validator: (v) {
                  final n = double.tryParse(
                    (v ?? '').trim().replaceAll(',', '.'),
                  );
                  return n == null || n < 0 || n > 100 ? 'De 0 a 100' : null;
                },
              ),
            ),
          ],
        ),
      ],
    );
  }
}
