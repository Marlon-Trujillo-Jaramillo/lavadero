import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../../app/di/providers.dart';
import '../../../../app/di/terminos_provider.dart';

/// Estado de la pantalla de reserva: catálogo + sucursales para elegir, más el resultado del envío.
class BookingState {
  const BookingState({
    this.servicios = const [],
    this.sucursales = const [],
    this.vehiculos = const [],
    this.isLoading = false,
    this.isSubmitting = false,
    this.errorMessage,
    this.reservaCreada,
    this.cotizacion,
    this.cupon,
    this.cuponError,
    this.isAplicandoCupon = false,
    this.profesionales = const [],
    this.horariosLibres,
    this.isCargandoHorarios = false,
  });

  final List<ServiceItem> servicios;
  final List<Sucursal> sucursales;

  /// Vehículos del cliente para elegir (opcional). Vacío si no tiene o si
  /// no se pudieron cargar: reservar no depende de ellos.
  final List<Vehiculo> vehiculos;
  final bool isLoading;
  final bool isSubmitting;
  final String? errorMessage;
  final Reserva? reservaCreada;

  /// Precio con la mejor promoción para el servicio y hora elegidos. `null`
  /// mientras no haya ambos o si no se pudo cotizar: se muestra el de lista.
  final Cotizacion? cotizacion;

  /// Cupón aplicado (ya validado por el backend) y, si el último que se
  /// intentó no sirvió, el motivo.
  final String? cupon;
  final String? cuponError;
  final bool isAplicandoCupon;

  /// Empleados de la sucursal elegida. Vacío = el paso no aparece.
  final List<Profesional> profesionales;

  /// Horarios libres del día según el backend. `null` mientras no se hayan
  /// cargado o si falló: la pantalla usa entonces su grilla fija.
  final List<DateTime>? horariosLibres;
  final bool isCargandoHorarios;

  BookingState copyWith({
    List<ServiceItem>? servicios,
    List<Sucursal>? sucursales,
    List<Vehiculo>? vehiculos,
    bool? isLoading,
    bool? isSubmitting,
    String? errorMessage,
    bool clearError = false,
    Reserva? reservaCreada,
    Cotizacion? cotizacion,
    bool limpiarCotizacion = false,
    String? cupon,
    bool limpiarCupon = false,
    String? cuponError,
    bool limpiarCuponError = false,
    bool? isAplicandoCupon,
    List<Profesional>? profesionales,
    List<DateTime>? horariosLibres,
    bool limpiarHorarios = false,
    bool? isCargandoHorarios,
  }) {
    return BookingState(
      servicios: servicios ?? this.servicios,
      sucursales: sucursales ?? this.sucursales,
      vehiculos: vehiculos ?? this.vehiculos,
      isLoading: isLoading ?? this.isLoading,
      isSubmitting: isSubmitting ?? this.isSubmitting,
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
      reservaCreada: reservaCreada ?? this.reservaCreada,
      cotizacion: limpiarCotizacion ? null : (cotizacion ?? this.cotizacion),
      cupon: limpiarCupon ? null : (cupon ?? this.cupon),
      cuponError: limpiarCuponError ? null : (cuponError ?? this.cuponError),
      isAplicandoCupon: isAplicandoCupon ?? this.isAplicandoCupon,
      profesionales: profesionales ?? this.profesionales,
      horariosLibres: limpiarHorarios
          ? null
          : (horariosLibres ?? this.horariosLibres),
      isCargandoHorarios: isCargandoHorarios ?? this.isCargandoHorarios,
    );
  }
}

final bookingControllerProvider =
    NotifierProvider<BookingController, BookingState>(BookingController.new);

class BookingController extends Notifier<BookingState> {
  /// Cada cotización lleva un número: si el cliente cambia de hora antes de
  /// que llegue la respuesta anterior, esa respuesta se descarta.
  int _cotizacion = 0;

  /// Igual para profesionales y horarios libres: gana la última consulta.
  int _consultaProfesionales = 0;
  int _consultaHorarios = 0;

  @override
  BookingState build() {
    // La vertical del negocio (`/negocio`) puede llegar después de la primera
    // carga: si cambia si se usan vehículos, se recargan las opciones.
    ref.listen(
      terminosProvider.select((t) => t.usaVehiculos),
      (_, _) => cargarOpciones(),
    );
    Future.microtask(cargarOpciones);
    return const BookingState(isLoading: true);
  }

  Future<void> cargarOpciones() async {
    final usaVehiculos = ref.read(terminosProvider).usaVehiculos;
    state = state.copyWith(isLoading: true, clearError: true);
    try {
      final servicios = await ref
          .read(catalogRepositoryProvider)
          .listarActivos();
      final sucursales = await ref
          .read(schedulingRepositoryProvider)
          .listarSucursales();
      state = state.copyWith(
        servicios: servicios,
        sucursales: sucursales,
        vehiculos: usaVehiculos ? await _vehiculosSinFallar() : const [],
        isLoading: false,
      );
    } on ApiException catch (e) {
      state = state.copyWith(isLoading: false, errorMessage: e.message);
    }
  }

  Future<void> reservar({
    required String sucursalId,
    required String servicioId,
    required DateTime fechaHoraInicio,
    String? vehiculoId,
    String? empleadoId,
  }) async {
    state = state.copyWith(isSubmitting: true, clearError: true);
    try {
      final reserva = await ref
          .read(schedulingRepositoryProvider)
          .crear(
            sucursalId: sucursalId,
            servicioId: servicioId,
            fechaHoraInicio: fechaHoraInicio,
            vehiculoId: ref.read(terminosProvider).usaVehiculos
                ? vehiculoId
                : null,
            codigoCupon: state.cupon,
            empleadoId: empleadoId,
          );
      state = state.copyWith(isSubmitting: false, reservaCreada: reserva);
    } on ApiException catch (e) {
      state = state.copyWith(isSubmitting: false, errorMessage: e.message);
    }
  }

  /// Empleados de la sucursal. Si no se pueden cargar, el paso no aparece:
  /// reservar sin elegir empleado sigue funcionando.
  Future<void> cargarProfesionales(String sucursalId) async {
    final consulta = ++_consultaProfesionales;
    // Nunca se muestran (ni se pueden elegir) los de la sucursal anterior.
    state = state.copyWith(profesionales: const []);
    try {
      final profesionales = await ref
          .read(schedulingRepositoryProvider)
          .listarProfesionales(sucursalId);
      if (consulta != _consultaProfesionales) return;
      state = state.copyWith(profesionales: profesionales);
    } on ApiException {
      if (consulta != _consultaProfesionales) return;
      state = state.copyWith(profesionales: const []);
    }
  }

  /// Horarios libres del día (con el empleado si eligió uno). Si falla, se
  /// vuelve a la grilla fija de la pantalla para no bloquear la reserva.
  Future<void> cargarHorarios({
    required String sucursalId,
    required String servicioId,
    required DateTime fecha,
    String? empleadoId,
  }) async {
    final consulta = ++_consultaHorarios;
    state = state.copyWith(limpiarHorarios: true, isCargandoHorarios: true);
    try {
      final horarios = await ref
          .read(schedulingRepositoryProvider)
          .horariosLibres(
            sucursalId: sucursalId,
            servicioId: servicioId,
            fecha: fecha,
            empleadoId: empleadoId,
          );
      if (consulta != _consultaHorarios) return;
      state = state.copyWith(
        horariosLibres: horarios,
        isCargandoHorarios: false,
      );
    } on ApiException {
      if (consulta != _consultaHorarios) return;
      state = state.copyWith(isCargandoHorarios: false);
    }
  }

  /// Sin servicio o sucursal no hay qué consultar: se descarta lo anterior.
  void limpiarHorarios() {
    _consultaHorarios++;
    state = state.copyWith(limpiarHorarios: true, isCargandoHorarios: false);
  }

  /// Cotiza el precio del servicio a esa hora con el cupón aplicado (si hay).
  /// Sin servicio u hora, limpia la cotización. Si falla, se queda el precio
  /// de lista: reservar no depende de esto.
  Future<void> cotizar({String? servicioId, DateTime? fechaHoraInicio}) async {
    final consulta = ++_cotizacion;
    if (servicioId == null || fechaHoraInicio == null) {
      state = state.copyWith(limpiarCotizacion: true);
      return;
    }
    try {
      final cotizacion = await ref
          .read(promocionRepositoryProvider)
          .cotizar(
            servicioId: servicioId,
            fechaHoraInicio: fechaHoraInicio,
            cupon: state.cupon,
          );
      if (consulta != _cotizacion) return;
      state = state.copyWith(cotizacion: cotizacion);
    } on ApiException catch (e) {
      if (consulta != _cotizacion) return;
      if (state.cupon != null) {
        // El cupón dejó de servir para esta hora (p. ej. vence antes de ese
        // día): se quita, se explica y se cotiza sin él.
        state = state.copyWith(limpiarCupon: true, cuponError: e.message);
        await cotizar(servicioId: servicioId, fechaHoraInicio: fechaHoraInicio);
        return;
      }
      state = state.copyWith(limpiarCotizacion: true);
    }
  }

  /// Valida el cupón cotizando con él. Si no sirve, queda el motivo en
  /// [BookingState.cuponError] y no se aplica.
  Future<void> aplicarCupon({
    required String codigo,
    required String servicioId,
    required DateTime fechaHoraInicio,
  }) async {
    final consulta = ++_cotizacion;
    state = state.copyWith(isAplicandoCupon: true, limpiarCuponError: true);
    try {
      final cotizacion = await ref
          .read(promocionRepositoryProvider)
          .cotizar(
            servicioId: servicioId,
            fechaHoraInicio: fechaHoraInicio,
            cupon: codigo,
          );
      if (consulta != _cotizacion) return;
      state = state.copyWith(
        cupon: codigo.trim().toUpperCase(),
        cotizacion: cotizacion,
        isAplicandoCupon: false,
      );
    } on ApiException catch (e) {
      if (consulta != _cotizacion) return;
      state = state.copyWith(isAplicandoCupon: false, cuponError: e.message);
    }
  }

  Future<void> quitarCupon({String? servicioId, DateTime? fechaHoraInicio}) {
    state = state.copyWith(limpiarCupon: true, limpiarCuponError: true);
    return cotizar(servicioId: servicioId, fechaHoraInicio: fechaHoraInicio);
  }

  /// Vuelve a la pantalla de elegir servicio/horario después de confirmar una reserva.
  void reiniciar() {
    state = BookingState(
      servicios: state.servicios,
      sucursales: state.sucursales,
      vehiculos: state.vehiculos,
      profesionales: state.profesionales,
    );
  }

  /// Agrega el vehículo recién creado desde la pantalla de reservar.
  void agregarVehiculo(Vehiculo vehiculo) {
    state = state.copyWith(vehiculos: [vehiculo, ...state.vehiculos]);
  }

  Future<List<Vehiculo>> _vehiculosSinFallar() async {
    try {
      return await ref.read(vehiculoRepositoryProvider).misVehiculos();
    } on ApiException {
      return const [];
    }
  }
}

/// Profesional elegido desde el inicio (fila de barberos) antes de abrir
/// "Reservar"; `null` = "Cualquiera". La pantalla de reserva lo mantiene al día
/// con su propia elección.
final profesionalElegidoProvider =
    NotifierProvider<ProfesionalElegidoController, String?>(
      ProfesionalElegidoController.new,
    );

class ProfesionalElegidoController extends Notifier<String?> {
  @override
  String? build() => null;

  void elegir(String? id) => state = id;
}

/// Profesionales para la fila del inicio: solo si el negocio tiene una única
/// sucursal (con varias no se sabe de cuál mostrarlos). Si falla, la fila no
/// aparece: reservar no depende de ella.
final profesionalesDelInicioProvider = FutureProvider<List<Profesional>>((
  ref,
) async {
  final repo = ref.read(schedulingRepositoryProvider);
  try {
    final sucursales = await repo.listarSucursales();
    if (sucursales.length != 1) return const [];
    return await repo.listarProfesionales(sucursales.single.id);
  } on ApiException {
    return const [];
  }
});

/// Servicio elegido para reservar. Vive fuera de la pantalla porque se puede
/// elegir desde el inicio (tarjeta de servicio) antes de abrir "Reservar".
final servicioElegidoProvider =
    NotifierProvider<ServicioElegidoController, ServiceItem?>(
      ServicioElegidoController.new,
    );

class ServicioElegidoController extends Notifier<ServiceItem?> {
  @override
  ServiceItem? build() => null;

  void elegir(ServiceItem? servicio) => state = servicio;
}
