package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.Herramienta;
import com.lavadero.assistant.application.port.LlamadaHerramienta;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.scheduling.application.command.CancelarReservaCommand;
import com.lavadero.scheduling.application.command.CrearReservaCommand;
import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.scheduling.application.command.MisReservasQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.BuscarHorariosLibresUseCase;
import com.lavadero.scheduling.application.usecase.CancelarReservaUseCase;
import com.lavadero.scheduling.application.usecase.CrearReservaUseCase;
import com.lavadero.scheduling.application.usecase.ListarMisReservasUseCase;
import com.lavadero.shared.application.exception.ApplicationException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerNegocioActualUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Lo único que el asistente puede hacer, siempre a nombre del cliente de la conversación y a través
 * de los casos de uso de los otros módulos (mismas validaciones, cupos y RLS que la app).
 *
 * <p>Privacidad: nada de lo que devuelve lleva nombre, correo ni teléfono de personas; solo
 * servicios, precios, sucursales y horarios. Es lo único que puede llegar a un modelo externo.
 */
@Component
public class HerramientasLavadero {

  static final String VER_SERVICIOS = "ver_servicios";
  static final String HORARIOS_LIBRES = "horarios_libres";
  static final String RESERVAR = "reservar";
  static final String MIS_RESERVAS = "mis_reservas";
  static final String CANCELAR_RESERVA = "cancelar_reserva";

  private static final int MAX_HORARIOS = 12;
  private static final int MAX_RESERVAS = 5;

  private final BuscarServiciosActivosUseCase buscarServicios;
  private final ListarSucursalesUseCase listarSucursales;
  private final BuscarHorariosLibresUseCase buscarHorariosLibres;
  private final CrearReservaUseCase crearReserva;
  private final ListarMisReservasUseCase listarMisReservas;
  private final CancelarReservaUseCase cancelarReserva;
  private final ObtenerNegocioActualUseCase obtenerNegocioActual;
  private final Clock reloj;

  public HerramientasLavadero(
      BuscarServiciosActivosUseCase buscarServicios,
      ListarSucursalesUseCase listarSucursales,
      BuscarHorariosLibresUseCase buscarHorariosLibres,
      CrearReservaUseCase crearReserva,
      ListarMisReservasUseCase listarMisReservas,
      CancelarReservaUseCase cancelarReserva,
      ObtenerNegocioActualUseCase obtenerNegocioActual,
      Clock reloj) {
    this.buscarServicios = buscarServicios;
    this.listarSucursales = listarSucursales;
    this.buscarHorariosLibres = buscarHorariosLibres;
    this.crearReserva = crearReserva;
    this.listarMisReservas = listarMisReservas;
    this.cancelarReserva = cancelarReserva;
    this.obtenerNegocioActual = obtenerNegocioActual;
    this.reloj = reloj;
  }

  // ---- Operaciones tipadas (las usa también el motor de reglas) ----

  /** Vertical del negocio actual ("LAVADERO", "BARBERIA"): decide cómo se presenta el asistente. */
  public String vertical() {
    return obtenerNegocioActual.execute(null).vertical();
  }

  public List<ServicioDto> servicios() {
    return buscarServicios.execute(null).stream()
        .sorted(Comparator.comparing(ServicioDto::precio))
        .toList();
  }

  public List<SucursalDto> sucursales() {
    return listarSucursales.execute(null).stream()
        .sorted(Comparator.comparing(SucursalDto::nombre))
        .toList();
  }

  public List<Instant> horariosLibres(UUID servicioId, LocalDate fecha, UUID sucursalId) {
    return buscarHorariosLibres.execute(
        new HorariosLibresQuery(sucursalOPrincipal(sucursalId), servicioId, fecha));
  }

  public ReservaDto reservar(
      UUID clienteId, UUID servicioId, LocalDateTime fechaHora, UUID sucursalId) {
    Instant inicio = fechaHora.atZone(FormatoAsistente.ZONA).toInstant();
    if (!inicio.isAfter(reloj.instant())) {
      throw new ValidationException("Ese horario ya pasó");
    }
    return crearReserva.execute(
        new CrearReservaCommand(
            clienteId, sucursalOPrincipal(sucursalId), servicioId, inicio, null));
  }

  /** Próximas reservas del cliente (no las pasadas), la más cercana primero. */
  public List<ReservaDto> proximasReservas(UUID clienteId) {
    Instant ahora = reloj.instant();
    return listarMisReservas.execute(new MisReservasQuery(clienteId, ahora, 50)).stream()
        .filter(r -> r.fechaHoraInicio().isAfter(ahora))
        .filter(r -> !"CANCELADA".equals(r.estado()) && !"COMPLETADA".equals(r.estado()))
        .sorted(Comparator.comparing(ReservaDto::fechaHoraInicio))
        .limit(MAX_RESERVAS)
        .toList();
  }

  public ReservaDto cancelar(UUID clienteId, UUID reservaId) {
    return cancelarReserva.execute(
        new CancelarReservaCommand(reservaId, clienteId, false, AlcanceSucursal.todoElTenant()));
  }

  public String nombreServicio(UUID servicioId) {
    return servicios().stream()
        .filter(s -> s.id().equals(servicioId))
        .map(ServicioDto::nombre)
        .findFirst()
        .orElse("Servicio");
  }

  private UUID sucursalOPrincipal(UUID sucursalId) {
    if (sucursalId != null) {
      return sucursalId;
    }
    return sucursales().stream()
        .findFirst()
        .map(SucursalDto::id)
        .orElseThrow(() -> new ValidationException("El lavadero aún no tiene sucursales"));
  }

  // ---- Interfaz para el modelo de lenguaje ----

  public List<Herramienta> definiciones() {
    return List.of(
        new Herramienta(
            VER_SERVICIOS,
            "Lista los servicios del lavadero con id, precio y duración, y las sucursales.",
            Map.of(),
            List.of()),
        new Herramienta(
            HORARIOS_LIBRES,
            "Horarios libres para un servicio en un día (hora de Colombia).",
            Map.of(
                "servicio_id", "id del servicio (de ver_servicios)",
                "fecha", "día en formato AAAA-MM-DD",
                "sucursal_id", "opcional; si no se da, la sucursal principal"),
            List.of("servicio_id", "fecha")),
        new Herramienta(
            RESERVAR,
            "Crea la reserva del cliente. Úsala solo después de que el cliente confirme servicio,"
                + " día y hora.",
            Map.of(
                "servicio_id", "id del servicio",
                "fecha_hora", "inicio en hora de Colombia, formato AAAA-MM-DDTHH:MM",
                "sucursal_id", "opcional"),
            List.of("servicio_id", "fecha_hora")),
        new Herramienta(
            MIS_RESERVAS, "Próximas reservas del cliente, con su id.", Map.of(), List.of()),
        new Herramienta(
            CANCELAR_RESERVA,
            "Cancela una reserva del cliente. Úsala solo si el cliente lo confirma.",
            Map.of("reserva_id", "id de la reserva (de mis_reservas)"),
            List.of("reserva_id")));
  }

  /** Ejecuta lo que pidió el modelo y devuelve el resultado como texto para el modelo. */
  public String ejecutar(UUID clienteId, LlamadaHerramienta llamada) {
    try {
      return switch (llamada.nombre()) {
        case VER_SERVICIOS -> textoServicios();
        case HORARIOS_LIBRES ->
            textoHorarios(
                horariosLibres(
                    uuid(llamada, "servicio_id"),
                    LocalDate.parse(requerido(llamada, "fecha")),
                    uuidOpcional(llamada, "sucursal_id")));
        case RESERVAR -> {
          ReservaDto reserva =
              reservar(
                  clienteId,
                  uuid(llamada, "servicio_id"),
                  LocalDateTime.parse(requerido(llamada, "fecha_hora")),
                  uuidOpcional(llamada, "sucursal_id"));
          yield "OK: reserva %s creada para %s, %s. Precio %s."
              .formatted(
                  reserva.id(),
                  nombreServicio(reserva.servicioId()),
                  FormatoAsistente.diaYHora(reserva.fechaHoraInicio()),
                  FormatoAsistente.precio(reserva.precio()));
        }
        case MIS_RESERVAS -> textoReservas(proximasReservas(clienteId));
        case CANCELAR_RESERVA -> {
          ReservaDto cancelada = cancelar(clienteId, uuid(llamada, "reserva_id"));
          yield "OK: reserva del %s cancelada."
              .formatted(FormatoAsistente.diaYHora(cancelada.fechaHoraInicio()));
        }
        default -> "ERROR: herramienta desconocida";
      };
    } catch (ApplicationException e) {
      return "ERROR: " + e.getMessage();
    } catch (IllegalArgumentException | DateTimeParseException e) {
      return "ERROR: datos inválidos en " + llamada.nombre();
    }
  }

  private String textoServicios() {
    String servicios =
        servicios().stream()
            .map(
                s ->
                    "- %s | %s | %s | id %s"
                        .formatted(
                            s.nombre(),
                            FormatoAsistente.precio(s.precio()),
                            FormatoAsistente.duracion(s.duracionEstimadaMinutos()),
                            s.id()))
            .collect(Collectors.joining("\n"));
    String sucursales =
        sucursales().stream()
            .map(s -> "- %s (%s) | id %s".formatted(s.nombre(), s.direccion(), s.id()))
            .collect(Collectors.joining("\n"));
    return "SERVICIOS:\n" + servicios + "\nSUCURSALES (la primera es la principal):\n" + sucursales;
  }

  private static String textoHorarios(List<Instant> libres) {
    if (libres.isEmpty()) {
      return "No hay horarios libres ese día.";
    }
    return libres.stream()
        .limit(MAX_HORARIOS)
        .map(i -> i.atZone(FormatoAsistente.ZONA).toLocalTime().toString())
        .collect(Collectors.joining(", ", "Libres (HH:MM): ", ""));
  }

  private String textoReservas(List<ReservaDto> reservas) {
    if (reservas.isEmpty()) {
      return "El cliente no tiene reservas próximas.";
    }
    Map<UUID, String> nombres =
        servicios().stream()
            .collect(
                Collectors.toMap(
                    ServicioDto::id, ServicioDto::nombre, (a, b) -> a, LinkedHashMap::new));
    Function<ReservaDto, String> linea =
        r ->
            "- %s | %s | %s | id %s"
                .formatted(
                    nombres.getOrDefault(r.servicioId(), "Servicio"),
                    FormatoAsistente.diaYHora(r.fechaHoraInicio()),
                    r.estado(),
                    r.id());
    return reservas.stream().map(linea).collect(Collectors.joining("\n"));
  }

  private static String requerido(LlamadaHerramienta llamada, String clave) {
    String valor = llamada.argumento(clave);
    if (valor == null) {
      throw new ValidationException("Falta '%s'".formatted(clave));
    }
    return valor;
  }

  private static UUID uuid(LlamadaHerramienta llamada, String clave) {
    return UUID.fromString(requerido(llamada, clave));
  }

  private static UUID uuidOpcional(LlamadaHerramienta llamada, String clave) {
    String valor = llamada.argumento(clave);
    return valor == null ? null : UUID.fromString(valor);
  }
}
