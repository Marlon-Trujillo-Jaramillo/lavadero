import 'package:flutter/material.dart';

import '../theme/design_tokens.dart';
import 'scroll_reveal.dart' show MedidorViewport;

/// Cifra que cuenta de 0 a [valor] una sola vez, la primera vez que se ve,
/// con desaceleración y dígitos tabulares. El lector de pantalla oye el valor
/// final ya formateado desde el primer cuadro, nunca los intermedios.
class ConteoAnimado extends StatefulWidget {
  const ConteoAnimado({
    super.key,
    required this.valor,
    required this.formato,
    this.estilo,
  });

  final num valor;
  final String Function(num) formato;
  final TextStyle? estilo;

  @override
  State<ConteoAnimado> createState() => _ConteoAnimadoState();
}

class _ConteoAnimadoState extends State<ConteoAnimado>
    with SingleTickerProviderStateMixin {
  late final MedidorViewport _medidor = MedidorViewport(context);
  AnimationController? _controller;
  Animation<double>? _curva;
  bool _escuchando = false;
  bool _iniciado = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_iniciado) return;
    _iniciado = true;
    if (MediaQuery.disableAnimationsOf(context)) return;
    WidgetsBinding.instance.addPostFrameCallback((_) => _preparar());
  }

  void _preparar() {
    if (!mounted) return;
    if (!_medidor.medir() || _medidor.visible) return _contar();
    _medidor.escuchar(_alHacerScroll);
    _escuchando = true;
  }

  void _alHacerScroll() {
    if (_medidor.visible) _contar();
  }

  void _contar() {
    _dejarDeEscuchar();
    final c = AnimationController(
      vsync: this,
      duration: LavaderoMotion.conteoDuracion,
    );
    _curva = CurvedAnimation(parent: c, curve: LavaderoMotion.emphasized);
    setState(() => _controller = c..forward());
  }

  void _dejarDeEscuchar() {
    if (!_escuchando) return;
    _escuchando = false;
    _medidor.dejarDeEscuchar(_alHacerScroll);
  }

  @override
  void dispose() {
    _dejarDeEscuchar();
    _controller?.dispose();
    super.dispose();
  }

  String _texto(double t) {
    final v = widget.valor * t;
    return widget.formato(widget.valor is int ? v.round() : v);
  }

  @override
  Widget build(BuildContext context) {
    final estilo = (widget.estilo ?? DefaultTextStyle.of(context).style)
        .copyWith(fontFeatures: LavaderoTypography.tabular);
    final reducido = MediaQuery.disableAnimationsOf(context);
    final curva = _curva;
    final Widget texto;
    if (reducido || (curva != null && _controller!.isCompleted)) {
      texto = Text(widget.formato(widget.valor), style: estilo);
    } else if (curva == null) {
      // Aún no es visible: arranca en 0.
      texto = Text(_texto(0), style: estilo);
    } else {
      texto = AnimatedBuilder(
        animation: curva,
        builder: (context, _) => Text(_texto(curva.value), style: estilo),
      );
    }
    return Semantics(
      label: widget.formato(widget.valor),
      excludeSemantics: true,
      child: texto,
    );
  }
}
