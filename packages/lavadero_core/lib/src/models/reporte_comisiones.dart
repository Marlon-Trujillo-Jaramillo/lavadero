/// Commission totals for one employee in the requested report range.
class ComisionEmpleado {
  const ComisionEmpleado({
    required this.empleadoId,
    required this.nombre,
    required this.servicios,
    required this.ventas,
    required this.comision,
  });

  factory ComisionEmpleado.fromJson(Map<String, dynamic> json) =>
      ComisionEmpleado(
        empleadoId: json['empleadoId'] as String,
        nombre: json['nombre'] as String,
        servicios: (json['servicios'] as num).toInt(),
        ventas: (json['ventas'] as num).toDouble(),
        comision: (json['comision'] as num).toDouble(),
      );

  final String empleadoId;
  final String nombre;
  final int servicios;
  final double ventas;
  final double comision;
}

/// Commissions, unassigned sales, and totals for a report range.
class ResumenComisiones {
  const ResumenComisiones({
    required this.moneda,
    required this.empleados,
    required this.serviciosSinAsignar,
    required this.ventasSinAsignar,
    required this.totalComisiones,
  });

  factory ResumenComisiones.fromJson(Map<String, dynamic> json) =>
      ResumenComisiones(
        moneda: json['moneda'] as String,
        empleados: (json['empleados'] as List<dynamic>)
            .map(
              (json) => ComisionEmpleado.fromJson(json as Map<String, dynamic>),
            )
            .toList(),
        serviciosSinAsignar: (json['serviciosSinAsignar'] as num).toInt(),
        ventasSinAsignar: (json['ventasSinAsignar'] as num).toDouble(),
        totalComisiones: (json['totalComisiones'] as num).toDouble(),
      );

  final String moneda;
  final List<ComisionEmpleado> empleados;
  final int serviciosSinAsignar;
  final double ventasSinAsignar;
  final double totalComisiones;
}
