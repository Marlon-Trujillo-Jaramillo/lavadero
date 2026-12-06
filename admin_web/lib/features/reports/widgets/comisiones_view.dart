import 'package:flutter/material.dart';
import 'package:lavadero_core/lavadero_core.dart';

/// Comisiones del periodo: una fila por empleado, la fila "Sin asignar" y el total.
class ComisionesView extends StatelessWidget {
  const ComisionesView({super.key, required this.comisiones});

  final ResumenComisiones comisiones;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final moneda = comisiones.moneda;
    final sinNada =
        comisiones.empleados.isEmpty && comisiones.serviciosSinAsignar == 0;
    final estiloEncabezado = theme.textTheme.labelSmall?.copyWith(
      color: scheme.onSurfaceVariant,
    );

    Widget fila(
      String nombre,
      int servicios,
      double ventas,
      double? comision,
    ) => Padding(
      padding: const EdgeInsets.symmetric(vertical: LavaderoSpacing.xs),
      child: Row(
        children: [
          Expanded(flex: 4, child: Text(nombre)),
          Expanded(
            flex: 2,
            child: Text('$servicios', textAlign: TextAlign.end),
          ),
          Expanded(
            flex: 3,
            child: Text(
              Formato.moneda(ventas, moneda),
              textAlign: TextAlign.end,
            ),
          ),
          Expanded(
            flex: 3,
            child: Text(
              comision == null ? '—' : Formato.moneda(comision, moneda),
              textAlign: TextAlign.end,
            ),
          ),
        ],
      ),
    );

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('Comisiones', style: theme.textTheme.titleMedium),
        const SizedBox(height: LavaderoSpacing.smd),
        if (sinNada)
          const EmptyState(
            icon: Icons.percent_rounded,
            title: 'Sin comisiones en este periodo',
            message:
                'Aparecen cuando se completan servicios con un empleado asignado.',
          )
        else
          LavaderoCard(
            child: Column(
              children: [
                Row(
                  children: [
                    Expanded(
                      flex: 4,
                      child: Text('EMPLEADO', style: estiloEncabezado),
                    ),
                    Expanded(
                      flex: 2,
                      child: Text(
                        'SERVICIOS',
                        style: estiloEncabezado,
                        textAlign: TextAlign.end,
                      ),
                    ),
                    Expanded(
                      flex: 3,
                      child: Text(
                        'VENTAS',
                        style: estiloEncabezado,
                        textAlign: TextAlign.end,
                      ),
                    ),
                    Expanded(
                      flex: 3,
                      child: Text(
                        'COMISIÓN',
                        style: estiloEncabezado,
                        textAlign: TextAlign.end,
                      ),
                    ),
                  ],
                ),
                const Divider(),
                for (final e in comisiones.empleados)
                  fila(e.nombre, e.servicios, e.ventas, e.comision),
                if (comisiones.serviciosSinAsignar > 0)
                  fila(
                    'Sin asignar',
                    comisiones.serviciosSinAsignar,
                    comisiones.ventasSinAsignar,
                    null,
                  ),
                const Divider(),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Total comisiones',
                        style: theme.textTheme.titleSmall,
                      ),
                    ),
                    Text(
                      Formato.moneda(comisiones.totalComisiones, moneda),
                      style: theme.textTheme.titleSmall?.copyWith(
                        color: scheme.primary,
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
      ],
    );
  }
}
