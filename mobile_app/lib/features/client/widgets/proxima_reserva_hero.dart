import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/terminos_provider.dart';
import 'carro_lavado.dart';

/// Tarjeta héroe del inicio con la reserva activa más cercana: servicio,
/// cuándo, y una barra que se llena a medida que se acerca la hora (o que
/// avanza el lavado, si ya está en curso).
class ProximaReservaHero extends ConsumerWidget {
  const ProximaReservaHero({
    super.key,
    required this.reserva,
    required this.servicio,
    required this.ahora,
    this.onTap,
  });

  final Reserva reserva;
  final ServiceItem? servicio;
  final DateTime ahora;
  final VoidCallback? onTap;

  /// Ventana de la cuenta regresiva: a más de un día, la barra arranca casi
  /// vacía.
  static const _ventana = Duration(hours: 24);

  bool get _enCurso =>
      reserva.estado == ReservaEstado.enProgreso ||
      !reserva.fechaHoraInicio.isAfter(ahora);

  double get _progreso {
    if (_enCurso) {
      final total = reserva.fechaHoraFin.difference(reserva.fechaHoraInicio);
      if (total.inSeconds <= 0) return 1;
      final hecho = total - _quedan;
      return (hecho.inSeconds / total.inSeconds).clamp(0.05, 1.0);
    }
    final falta = reserva.fechaHoraInicio.difference(ahora);
    return (1 - falta.inSeconds / _ventana.inSeconds).clamp(0.05, 1.0);
  }

  /// Si el lavado arrancó antes de su hora agendada, lo que queda nunca
  /// puede superar la duración del servicio.
  Duration get _quedan {
    final total = reserva.fechaHoraFin.difference(reserva.fechaHoraInicio);
    final hastaFin = reserva.fechaHoraFin.difference(ahora);
    return hastaFin > total ? total : hastaFin;
  }

  String get _faltaTexto {
    if (_enCurso) {
      final quedan = _quedan;
      return quedan.inMinutes > 0
          ? 'Quedan ${Formato.duracion(quedan)}'
          : 'Por terminar';
    }
    final falta = reserva.fechaHoraInicio.difference(ahora);
    if (falta.inMinutes < 60) return 'En ${math.max(1, falta.inMinutes)} min';
    if (falta < _ventana) return 'En ${Formato.duracion(falta)}';
    return Formato.diaRelativo(reserva.fechaHoraInicio.toLocal(), ahora: ahora);
  }

  Widget _detalle(
    ThemeData theme,
    Terminos t,
    IdentidadVisual identidad,
    DateTime inicio,
    Color secundario,
  ) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(
        servicio?.nombre ?? 'Tu ${t.servicio}',
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: theme.textTheme.titleLarge?.copyWith(
          color: identidad.sobreProfundo,
        ),
      ),
      const SizedBox(height: LavaderoSpacing.xxs),
      Text(
        '${Formato.diaRelativo(inicio, ahora: ahora)} · '
        '${Formato.hora(inicio)} · ${reserva.duracionEstimadaMinutos} min',
        style: theme.textTheme.bodyMedium?.copyWith(
          color: secundario,
          fontFeatures: LavaderoTypography.tabular,
        ),
      ),
    ],
  );

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final t = ref.watch(terminosProvider);
    final theme = Theme.of(context);
    final inicio = reserva.fechaHoraInicio.toLocal();
    final identidad = IdentidadVisual.of(context);
    final secundario = identidad.sobreProfundoSuave;
    return Semantics(
      button: onTap != null,
      label: 'Próxima reserva',
      child: LavaderoCard(
        onTap: onTap,
        gradient: identidad.profundo,
        padding: const EdgeInsets.all(LavaderoSpacing.lg - LavaderoSpacing.xs),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                GlassPill(
                  label: _enCurso ? 'Lavando ahora' : 'Próxima reserva',
                  icon: _enCurso
                      ? t.iconoServicio
                      : Icons.event_available_rounded,
                ),
                const Spacer(),
                Icon(Icons.arrow_forward_rounded, color: secundario),
              ],
            ),
            const SizedBox(height: LavaderoSpacing.md),
            // En lavaderos, el carro muestra el estado real: sucio antes de la
            // hora y, mientras lo lavan, espuma, agua y brillo según el avance.
            if (t.usaVehiculos)
              Row(
                children: [
                  Expanded(
                    child: _detalle(theme, t, identidad, inicio, secundario),
                  ),
                  const SizedBox(width: LavaderoSpacing.md),
                  SizedBox(
                    width: LavaderoSizes.carroTarjetaAncho,
                    height: LavaderoSizes.carroTarjetaAlto,
                    child: CarroLavado(progreso: _enCurso ? _progreso : 0),
                  ),
                ],
              )
            else
              _detalle(theme, t, identidad, inicio, secundario),
            const SizedBox(height: LavaderoSpacing.md),
            Row(
              children: [
                Expanded(
                  child: TweenAnimationBuilder<double>(
                    tween: Tween(begin: 0, end: _progreso),
                    duration: LavaderoMotion.slow * 2,
                    curve: LavaderoMotion.emphasized,
                    builder: (context, value, _) => LinearProgressIndicator(
                      value: value,
                      minHeight: LavaderoSpacing.sm,
                      borderRadius: BorderRadius.circular(LavaderoRadii.full),
                      backgroundColor: identidad.sobreProfundo.withValues(
                        alpha: 0.2,
                      ),
                      color: identidad.sobreProfundo,
                    ),
                  ),
                ),
                const SizedBox(width: LavaderoSpacing.md),
                Text(
                  _faltaTexto,
                  style: theme.textTheme.labelLarge?.copyWith(
                    color: identidad.sobreProfundo,
                    fontFeatures: LavaderoTypography.tabular,
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

/// Héroe alternativo cuando no hay reservas activas: invita a reservar.
class ReservarCtaHero extends ConsumerWidget {
  const ReservarCtaHero({super.key, required this.onReservar});

  final VoidCallback onReservar;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final t = ref.watch(terminosProvider);
    final theme = Theme.of(context);
    final identidad = IdentidadVisual.of(context);
    return LavaderoCard(
      gradient: identidad.profundo,
      padding: const EdgeInsets.all(LavaderoSpacing.lg - LavaderoSpacing.xs),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const GlassPill(
            label: 'Sin reservas activas',
            icon: Icons.bolt_rounded,
          ),
          const SizedBox(height: LavaderoSpacing.md),
          Text(
            'Agenda tu próximo ${t.servicio}',
            style: theme.textTheme.titleLarge?.copyWith(
              color: identidad.sobreProfundo,
            ),
          ),
          const SizedBox(height: LavaderoSpacing.xxs),
          Text(
            'Elige servicio, día y hora en segundos.',
            style: theme.textTheme.bodyMedium?.copyWith(
              color: identidad.sobreProfundoSuave,
            ),
          ),
          const SizedBox(height: LavaderoSpacing.md),
          FilledButton.icon(
            onPressed: onReservar,
            style: FilledButton.styleFrom(
              backgroundColor: identidad.sobreProfundo,
              foregroundColor: identidad.siempreOscura
                  ? identidad.profundo.colors.first
                  : identidad.colorMarca,
              minimumSize: const Size(0, LavaderoSizes.minTapTarget),
            ),
            icon: const Icon(Icons.add_rounded),
            label: const Text('Reservar ahora'),
          ),
        ],
      ),
    );
  }
}
