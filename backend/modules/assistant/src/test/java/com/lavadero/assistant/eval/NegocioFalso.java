package com.lavadero.assistant.eval;

import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.tenant.application.dto.SucursalDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class NegocioFalso extends HerramientasLavadero {

  static final ZoneId ZONA = ZoneId.of("America/Bogota");
  static final LocalDate HOY = LocalDate.of(2026, 12, 9);
  static final Clock RELOJ = Clock.fixed(HOY.atTime(10, 0).atZone(ZONA).toInstant(), ZONA);

  private final String negocio;
  private final List<ServicioDto> catalogo;
  private final SucursalDto sucursal;
  private EfectoNegocio efecto = EfectoNegocio.ninguno();

  NegocioFalso(String negocio) {
    super(null, null, null, null, null, null, null, RELOJ);
    if (!negocio.equals("lavadero") && !negocio.equals("barberia")) {
      throw new IllegalArgumentException("Negocio de evaluación desconocido: " + negocio);
    }
    this.negocio = negocio;
    this.catalogo = catalogo(negocio);
    this.sucursal = new SucursalDto(id("sucursal"), "Sucursal principal", "Calle 1 # 1-1", 1);
  }

  @Override
  public String vertical() {
    return negocio.equals("barberia") ? "BARBERIA" : "LAVADERO";
  }

  @Override
  public List<ServicioDto> servicios() {
    return catalogo;
  }

  @Override
  public List<SucursalDto> sucursales() {
    return List.of(sucursal);
  }

  @Override
  public List<Instant> horariosLibres(UUID servicioId, LocalDate fecha, UUID sucursalId) {
    ServicioDto servicio = servicio(servicioId);
    List<Instant> libres = calcularHorarios(fecha);
    registrar(new EfectoNegocio("horarios", servicio.nombre(), fecha.toString(), null, null));
    return libres;
  }

  @Override
  public ReservaDto reservar(
      UUID clienteId, UUID servicioId, LocalDateTime fechaHora, UUID sucursalId) {
    ServicioDto servicio = servicio(servicioId);
    Instant inicio = fechaHora.atZone(ZONA).toInstant();
    if (!calcularHorarios(fechaHora.toLocalDate()).contains(inicio)) {
      throw new ValidationException("Ese horario no está libre");
    }
    ReservaDto creada =
        reserva(
            id("reserva-creada-" + servicio.nombre() + "-" + fechaHora),
            clienteId,
            servicio,
            fechaHora);
    registrar(
        new EfectoNegocio(
            "reservar",
            servicio.nombre(),
            fechaHora.toLocalDate().toString(),
            fechaHora.toLocalTime().toString(),
            null));
    return creada;
  }

  @Override
  public List<ReservaDto> proximasReservas(UUID clienteId) {
    List<ReservaDto> reservas = reservas(clienteId);
    registrar(new EfectoNegocio("mis_reservas", null, null, null, null));
    return reservas;
  }

  /**
   * El inicio de las reservas próximas sin registrar efecto: es lo que el caso de uso le manda al
   * grafo en cada turno, no una consulta que el cliente pidió.
   */
  List<LocalDateTime> iniciosProximos(UUID clienteId) {
    return reservas(clienteId).stream()
        .map(r -> r.fechaHoraInicio().atZone(ZONA).toLocalDateTime())
        .toList();
  }

  @Override
  public ReservaDto cancelar(UUID clienteId, UUID reservaId) {
    List<ReservaDto> reservas = reservas(clienteId);
    for (int i = 0; i < reservas.size(); i++) {
      if (reservas.get(i).id().equals(reservaId)) {
        registrar(new EfectoNegocio("cancelar", null, null, null, i + 1));
        return reservas.get(i);
      }
    }
    throw new ValidationException("La reserva no existe");
  }

  /** Para medir solo el efecto del segundo turno. */
  void olvidarEfecto() {
    efecto = EfectoNegocio.ninguno();
  }

  EfectoNegocio efecto() {
    return efecto;
  }

  /** El texto del consejo no se evalúa aquí (lo valida AconsejadorServicios): solo el efecto. */
  String aconsejar() {
    registrar(new EfectoNegocio("consejo", null, null, null, null));
    return "Te recomiendo uno de nuestros servicios.";
  }

  /** La base de conocimiento no se evalúa aquí (tiene sus propias evals): solo el efecto. */
  String preguntar() {
    registrar(new EfectoNegocio("pregunta", null, null, null, null));
    return "Según la base de conocimiento del negocio.";
  }

  private void registrar(EfectoNegocio nuevo) {
    if (nuevo.prioridad() > efecto.prioridad()) {
      efecto = nuevo;
    }
  }

  private List<Instant> calcularHorarios(LocalDate fecha) {
    if (fecha.isBefore(HOY) || fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
      return List.of();
    }
    List<Instant> libres = new ArrayList<>();
    for (LocalTime hora = LocalTime.of(8, 0);
        !hora.isAfter(LocalTime.of(17, 30));
        hora = hora.plusMinutes(30)) {
      boolean ocupado = hora.equals(LocalTime.of(11, 0)) || hora.equals(LocalTime.of(15, 0));
      boolean pasadoHoy = fecha.equals(HOY) && !hora.isAfter(LocalTime.of(10, 0));
      if (!ocupado && !pasadoHoy) {
        libres.add(fecha.atTime(hora).atZone(ZONA).toInstant());
      }
    }
    return List.copyOf(libres);
  }

  private List<ReservaDto> reservas(UUID clienteId) {
    if (negocio.equals("lavadero")) {
      return List.of(
          reserva(
              id("reserva-1"),
              clienteId,
              servicio("Lavado completo"),
              LocalDateTime.of(2026, 12, 10, 9, 0)),
          reserva(
              id("reserva-2"),
              clienteId,
              servicio("Lavado premium"),
              LocalDateTime.of(2026, 12, 12, 16, 0)));
    }
    return List.of(
        reserva(
            id("reserva-1"), clienteId, servicio("Fade"), LocalDateTime.of(2026, 12, 10, 16, 0)),
        reserva(
            id("reserva-2"),
            clienteId,
            servicio("Corte + barba"),
            LocalDateTime.of(2026, 12, 12, 10, 0)));
  }

  private ReservaDto reserva(
      UUID reservaId, UUID clienteId, ServicioDto servicio, LocalDateTime fechaHora) {
    Instant inicio = fechaHora.atZone(ZONA).toInstant();
    return new ReservaDto(
        reservaId,
        sucursal.id(),
        servicio.id(),
        clienteId,
        inicio,
        inicio.plusSeconds(servicio.duracionEstimadaMinutos() * 60L),
        servicio.duracionEstimadaMinutos(),
        servicio.precio(),
        "COP",
        "PENDIENTE",
        null,
        null,
        null,
        servicio.precio(),
        null,
        null,
        null,
        null);
  }

  private ServicioDto servicio(UUID servicioId) {
    return catalogo.stream()
        .filter(s -> s.id().equals(servicioId))
        .findFirst()
        .orElseThrow(() -> new ValidationException("El servicio no existe"));
  }

  private ServicioDto servicio(String nombre) {
    return catalogo.stream().filter(s -> s.nombre().equals(nombre)).findFirst().orElseThrow();
  }

  private UUID id(String clave) {
    return UUID.nameUUIDFromBytes(
        ("eval:" + negocio + ":" + clave).getBytes(StandardCharsets.UTF_8));
  }

  private static List<ServicioDto> catalogo(String negocio) {
    if (negocio.equals("lavadero")) {
      return List.of(
          servicio(negocio, "Lavado de moto", 15_000, 30),
          servicio(negocio, "Lavado básico", 25_000, 30),
          servicio(negocio, "Lavado completo", 45_000, 60),
          servicio(negocio, "Lavado de camioneta", 55_000, 60),
          servicio(negocio, "Lavado premium", 80_000, 90));
    }
    return List.of(
        servicio(negocio, "Diseño / líneas", 15_000, 20),
        servicio(negocio, "Perfilado de barba", 18_000, 20),
        servicio(negocio, "Corte niño", 20_000, 25),
        servicio(negocio, "Corte clásico", 25_000, 30),
        servicio(negocio, "Afeitado con toalla caliente", 28_000, 35),
        servicio(negocio, "Fade", 30_000, 40),
        servicio(negocio, "Corte + barba", 40_000, 50));
  }

  private static ServicioDto servicio(String negocio, String nombre, int precio, int minutos) {
    UUID id =
        UUID.nameUUIDFromBytes(
            ("eval:" + negocio + ":servicio:" + nombre).getBytes(StandardCharsets.UTF_8));
    return new ServicioDto(id, nombre, "", minutos, BigDecimal.valueOf(precio), "COP", true);
  }
}
