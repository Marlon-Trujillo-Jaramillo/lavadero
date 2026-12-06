import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';

Map<String, dynamic> _reservaJson() => {
  'id': 'r-1',
  'sucursalId': 'suc-1',
  'servicioId': 'ser-1',
  'clienteId': 'c-1',
  'fechaHoraInicio': '2026-12-05T14:00:00.000Z',
  'fechaHoraFin': '2026-12-05T15:00:00.000Z',
  'duracionEstimadaMinutos': 60,
  'precio': 45000,
  'moneda': 'COP',
  'estado': 'PENDIENTE',
  'vehiculoId': 'v-1',
  'vehiculoPlaca': 'ABC123',
  'promocionId': 'p-1',
  'precioLista': 50000,
  'clienteNombre': 'Carlos',
  'clienteTelefono': '3001234567',
  'empleadoId': 'e-1',
  'empleadoNombre': 'Ana',
};

Reserva _reserva({
  String? empleadoId = 'e-1',
  String? empleadoNombre = 'Ana',
}) => Reserva(
  id: 'r-1',
  sucursalId: 'suc-1',
  servicioId: 'ser-1',
  clienteId: 'c-1',
  fechaHoraInicio: DateTime.utc(2026, 12, 5, 14),
  fechaHoraFin: DateTime.utc(2026, 12, 5, 15),
  duracionEstimadaMinutos: 60,
  precio: 45000,
  moneda: 'COP',
  estado: ReservaEstado.pendiente,
  vehiculoId: 'v-1',
  vehiculoPlaca: 'ABC123',
  promocionId: 'p-1',
  precioLista: 50000,
  clienteNombre: 'Carlos',
  clienteTelefono: '3001234567',
  empleadoId: empleadoId,
  empleadoNombre: empleadoNombre,
);

Map<String, dynamic> _empleadoJson() => {
  'id': 'e-1',
  'email': 'ana@example.com',
  'nombre': 'Ana',
  'sucursalId': 'suc-1',
  'estado': 'ACTIVO',
  'comisionPorcentaje': 45.5,
};

Empleado _empleado({double comisionPorcentaje = 45.5}) => Empleado(
  id: 'e-1',
  email: 'ana@example.com',
  nombre: 'Ana',
  sucursalId: 'suc-1',
  estado: 'ACTIVO',
  comisionPorcentaje: comisionPorcentaje,
);

void main() {
  group('Reserva employee JSON', () {
    test('round-trips employee data', () {
      final json = _reservaJson();

      final reserva = Reserva.fromJson(json);

      expect(reserva.empleadoId, 'e-1');
      expect(reserva.empleadoNombre, 'Ana');
      expect(reserva.toJson(), json);
    });

    test('accepts missing employee data and serializes it as null', () {
      final json = _reservaJson()
        ..remove('empleadoId')
        ..remove('empleadoNombre');

      final reserva = Reserva.fromJson(json);

      expect(reserva.empleadoId, isNull);
      expect(reserva.empleadoNombre, isNull);
      expect(reserva.toJson(), containsPair('empleadoId', null));
      expect(reserva.toJson(), containsPair('empleadoNombre', null));
    });
  });

  group('Reserva employee value semantics', () {
    test('identical employee data has equal value and hashCode', () {
      expect(_reserva(), _reserva());
      expect(_reserva().hashCode, _reserva().hashCode);
    });

    test('employee id participates in equality and hashCode', () {
      final other = _reserva(empleadoId: 'e-2');

      expect(_reserva(), isNot(other));
      expect(_reserva().hashCode, isNot(other.hashCode));
    });

    test('employee name participates in equality and hashCode', () {
      final other = _reserva(empleadoNombre: 'Beatriz');

      expect(_reserva(), isNot(other));
      expect(_reserva().hashCode, isNot(other.hashCode));
    });
  });

  group('Empleado commission', () {
    test('defaults to zero in the constructor and missing JSON', () {
      const direct = Empleado(
        id: 'e-1',
        email: 'ana@example.com',
        nombre: 'Ana',
        sucursalId: 'suc-1',
        estado: 'ACTIVO',
      );
      final json = _empleadoJson()..remove('comisionPorcentaje');

      final decoded = Empleado.fromJson(json);

      expect(direct.comisionPorcentaje, 0);
      expect(decoded.comisionPorcentaje, 0);
      expect(decoded.toJson(), containsPair('comisionPorcentaje', 0));
    });

    test('reads integer and decimal JSON numbers as doubles', () {
      final integer = Empleado.fromJson(
        _empleadoJson()..['comisionPorcentaje'] = 45,
      );
      final decimal = Empleado.fromJson(_empleadoJson());

      expect(integer.comisionPorcentaje, 45);
      expect(integer.comisionPorcentaje, isA<double>());
      expect(decimal.comisionPorcentaje, 45.5);
      expect(decimal.toJson(), _empleadoJson());
    });

    test('commission participates in equality and hashCode', () {
      final other = _empleado(comisionPorcentaje: 50);

      expect(_empleado(), _empleado());
      expect(_empleado().hashCode, _empleado().hashCode);
      expect(_empleado(), isNot(other));
      expect(_empleado().hashCode, isNot(other.hashCode));
    });
  });

  test('Profesional parses its public employee data', () {
    final profesional = Profesional.fromJson({'id': 'e-1', 'nombre': 'Ana'});

    expect(profesional.id, 'e-1');
    expect(profesional.nombre, 'Ana');
  });

  test('ComisionEmpleado parses numeric JSON through num', () {
    final fila = ComisionEmpleado.fromJson({
      'empleadoId': 'e-1',
      'nombre': 'Ana',
      'servicios': 3,
      'ventas': 120000,
      'comision': 54000.5,
    });

    expect(fila.empleadoId, 'e-1');
    expect(fila.nombre, 'Ana');
    expect(fila.servicios, 3);
    expect(fila.ventas, 120000);
    expect(fila.ventas, isA<double>());
    expect(fila.comision, 54000.5);
  });

  test('ResumenComisiones parses rows, unassigned sales, and totals', () {
    final resumen = ResumenComisiones.fromJson({
      'moneda': 'COP',
      'empleados': [
        {
          'empleadoId': 'e-1',
          'nombre': 'Ana',
          'servicios': 3,
          'ventas': 120000,
          'comision': 54000.5,
        },
      ],
      'serviciosSinAsignar': 2,
      'ventasSinAsignar': 50000,
      'totalComisiones': 54000.5,
    });

    expect(resumen.moneda, 'COP');
    expect(resumen.empleados.single.nombre, 'Ana');
    expect(resumen.empleados.single.comision, 54000.5);
    expect(resumen.serviciosSinAsignar, 2);
    expect(resumen.ventasSinAsignar, 50000);
    expect(resumen.ventasSinAsignar, isA<double>());
    expect(resumen.totalComisiones, 54000.5);
  });
}
