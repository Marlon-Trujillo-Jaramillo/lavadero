package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.Intencion;
import com.lavadero.assistant.application.port.Intencion.Accion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.shared.application.exception.ApplicationException;
import java.text.Normalizer;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Respaldo sin IA y sin costo: entiende lo básico de un mensaje en español (servicio, día, hora,
 * "mis reservas", "cancelar") y responde con datos reales del lavadero. Lo usa el caso de uso
 * cuando no hay modelo configurado, se agotó la cuota o el modelo falla.
 *
 * <p>No guarda estado: completa lo que falta (servicio, día u hora) leyendo los mensajes anteriores
 * del cliente, del más reciente al más antiguo.
 */
@Component
public class MotorReglas {

  private static final int PASO_MINUTOS = 30;
  private static final Set<String> PALABRAS_GENERICAS =
      Set.of("lavado", "lavar", "de", "del", "la", "el", "y", "con", "para", "servicio", "carro");
  private static final Map<String, DayOfWeek> DIAS =
      Map.of(
          "lunes", DayOfWeek.MONDAY,
          "martes", DayOfWeek.TUESDAY,
          "miercoles", DayOfWeek.WEDNESDAY,
          "jueves", DayOfWeek.THURSDAY,
          "viernes", DayOfWeek.FRIDAY,
          "sabado", DayOfWeek.SATURDAY,
          "domingo", DayOfWeek.SUNDAY);
  private static final Pattern HORA =
      Pattern.compile(
          "(?:\\ba\\s+las?\\s+|\\blas\\s+|\\b)(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?(?=\\W|$)");
  private static final Pattern FECHA_NUMERICA = Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})\\b");
  private static final Pattern MANANA_DIA = Pattern.compile("(?<!la )\\bmanana\\b");
  private static final Pattern CANCELAR_NUMERO =
      Pattern.compile("cancel\\w*\\s+(?:la\\s+)?(\\d)\\b");

  private final HerramientasLavadero herramientas;
  private final Clock reloj;

  public MotorReglas(HerramientasLavadero herramientas, Clock reloj) {
    this.herramientas = herramientas;
    this.reloj = reloj;
  }

  public String responder(UUID clienteId, List<MensajeChat> historial, String mensaje) {
    try {
      return actuar(clienteId, interpretar(mensaje, historial));
    } catch (ApplicationException e) {
      return sinCompletar(e);
    }
  }

  /** Lo que hoy entienden las reglas de un mensaje, completando con lo que dijo antes. */
  public Intencion interpretar(String mensaje, List<MensajeChat> historial) {
    String actual = normalizar(mensaje);
    List<String> anteriores = mensajesAnterioresDelCliente(historial);

    Matcher cancelarNumero = CANCELAR_NUMERO.matcher(actual);
    if (cancelarNumero.find()) {
      return new Intencion(
          Accion.CANCELAR, null, null, null, Integer.parseInt(cancelarNumero.group(1)));
    }
    if (actual.contains("cancel")) {
      return Intencion.de(Accion.CANCELAR);
    }
    if (actual.contains("mis reservas")
        || actual.contains("mi reserva")
        || actual.contains("mi cita")
        || actual.contains("tengo reserva")
        || actual.contains("tengo cita")) {
      return Intencion.de(Accion.MIS_RESERVAS);
    }

    List<ServicioDto> servicios = herramientas.servicios();
    Optional<ServicioDto> servicio =
        buscarEnOrden(actual, anteriores, texto -> servicioMencionado(texto, servicios));
    Optional<LocalDate> fecha = buscarEnOrden(actual, anteriores, this::fechaMencionada);
    Optional<LocalTime> hora = horaMencionada(actual);

    boolean quiereReservar =
        servicio.isPresent()
            || fecha.isPresent()
            || hora.isPresent()
            || contieneAlguna(
                actual,
                "reserv",
                "agend",
                "cita",
                "turno",
                "horario",
                "disponib",
                "lavar",
                "puedo ir",
                "cupo");
    boolean preguntaPrecios =
        contieneAlguna(
            actual,
            "precio",
            "cuanto",
            "vale",
            "cuesta",
            "servicios",
            "que hacen",
            "ofrecen",
            "lista");

    if (!quiereReservar) {
      return Intencion.de(preguntaPrecios ? Accion.SERVICIOS : Accion.SALUDO);
    }
    String nombre = servicio.map(ServicioDto::nombre).orElse(null);
    LocalDate dia = fecha.orElse(null);
    if (nombre == null || dia == null) {
      return new Intencion(Accion.ACLARAR, nombre, dia, hora.orElse(null), null);
    }
    return hora.isEmpty()
        ? new Intencion(Accion.HORARIOS, nombre, dia, null, null)
        : new Intencion(Accion.RESERVAR, nombre, dia, hora.get(), null);
  }

  /**
   * Hace lo que pide la intención sobre el negocio y redacta la respuesta con las plantillas. La
   * comparten el modelo y las reglas: mismas validaciones, mismos textos.
   */
  public String actuar(UUID clienteId, Intencion intencion) {
    try {
      return actuarSinErrores(clienteId, intencion);
    } catch (ApplicationException e) {
      return sinCompletar(e);
    }
  }

  private static String sinCompletar(ApplicationException e) {
    return "No pude completar eso: " + e.getMessage() + ". ¿Probamos con otro horario?";
  }

  private String actuarSinErrores(UUID clienteId, Intencion intencion) {
    switch (intencion.accion()) {
      case CANCELAR -> {
        return intencion.numeroReserva() == null
            ? listarParaCancelar(clienteId)
            : cancelarPorNumero(clienteId, intencion.numeroReserva());
      }
      case MIS_RESERVAS -> {
        return textoMisReservas(clienteId);
      }
      default -> {
        // Las demás acciones usan el catálogo.
      }
    }
    List<ServicioDto> servicios = herramientas.servicios();
    if (servicios.isEmpty()) {
      return "En este momento no tenemos servicios disponibles para reservar. Un empleado te"
          + " escribirá pronto.";
    }
    Optional<ServicioDto> servicio = servicioPorNombre(servicios, intencion.servicio());
    return switch (intencion.accion()) {
      case SERVICIOS -> textoServicios(servicios) + "\n\n¿Cuál te gustaría y para qué día?";
      case SALUDO -> saludo(servicios);
      case OTRA ->
          "Eso lo ve un empleado: te escribirá pronto. Mientras tanto, estos son nuestros"
              + " servicios:\n"
              + textoServicios(servicios);
      case RESERVAR ->
          servicio.isPresent() && intencion.fecha() != null && intencion.hora() != null
              ? reservar(clienteId, servicio.get(), intencion.fecha(), intencion.hora())
              : pedirLoQueFalta(servicios, servicio, intencion);
      default -> pedirLoQueFalta(servicios, servicio, intencion);
    };
  }

  /** ACLARAR y HORARIOS: pregunta el dato que falta o, si ya están servicio y día, la hora. */
  private String pedirLoQueFalta(
      List<ServicioDto> servicios, Optional<ServicioDto> servicio, Intencion intencion) {
    if (servicio.isEmpty()) {
      return "¡Con gusto te agendo! ¿Qué servicio quieres?\n\n" + textoServicios(servicios);
    }
    if (intencion.fecha() == null) {
      return "Perfecto, %s (%s). ¿Para qué día? Puedes decirme \"hoy\", \"mañana\" o un día de la semana."
          .formatted(servicio.get().nombre(), FormatoAsistente.precio(servicio.get().precio()));
    }
    return textoHorarios(servicio.get(), intencion.fecha());
  }

  private static Optional<ServicioDto> servicioPorNombre(
      List<ServicioDto> servicios, String nombre) {
    return nombre == null
        ? Optional.empty()
        : servicios.stream().filter(s -> s.nombre().equalsIgnoreCase(nombre)).findFirst();
  }

  private String reservar(UUID clienteId, ServicioDto servicio, LocalDate fecha, LocalTime hora) {
    List<Instant> libres = herramientas.horariosLibres(servicio.id(), fecha, null);
    Instant pedido = fecha.atTime(hora).atZone(FormatoAsistente.ZONA).toInstant();
    if (!libres.contains(pedido)) {
      return "A las %s no tengo cupo para %s el %s. %s"
          .formatted(
              FormatoAsistente.hora(pedido),
              servicio.nombre(),
              FormatoAsistente.dia(fecha),
              libres.isEmpty()
                  ? "Ese día ya no quedan horarios. ¿Probamos otro día?"
                  : "Estos sí están libres:\n" + listaHoras(libres) + "\n¿Cuál te sirve?");
    }
    ReservaDto reserva =
        herramientas.reservar(clienteId, servicio.id(), LocalDateTime.of(fecha, hora), null);
    return "¡Listo! Quedaste agendado ✅\n%s\n%s\nPrecio: %s\n\nSi necesitas cancelar, escríbeme \"cancelar\"."
        .formatted(
            servicio.nombre(),
            capitalizar(FormatoAsistente.diaYHora(reserva.fechaHoraInicio())),
            FormatoAsistente.precio(reserva.precio()));
  }

  private String textoHorarios(ServicioDto servicio, LocalDate fecha) {
    List<Instant> libres = herramientas.horariosLibres(servicio.id(), fecha, null);
    if (libres.isEmpty()) {
      return "El %s ya no tengo horarios para %s. ¿Te sirve otro día?"
          .formatted(FormatoAsistente.dia(fecha), servicio.nombre());
    }
    return "Para %s el %s tengo libre:\n%s\n¿A qué hora te agendo?"
        .formatted(servicio.nombre(), FormatoAsistente.dia(fecha), listaHoras(libres));
  }

  private String textoMisReservas(UUID clienteId) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (reservas.isEmpty()) {
      return "No tienes reservas próximas. ¿Quieres agendar una?";
    }
    return "Tus próximas reservas:\n" + enumerarReservas(reservas);
  }

  private String listarParaCancelar(UUID clienteId) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (reservas.isEmpty()) {
      return "No tienes reservas próximas para cancelar.";
    }
    return "¿Cuál quieres cancelar? Escríbeme \"cancelar\" y el número:\n"
        + enumerarReservas(reservas);
  }

  private String cancelarPorNumero(UUID clienteId, int numero) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (numero < 1 || numero > reservas.size()) {
      return reservas.isEmpty()
          ? "No tienes reservas próximas para cancelar."
          : "No encuentro esa reserva. Estas son las tuyas:\n" + enumerarReservas(reservas);
    }
    ReservaDto cancelada = herramientas.cancelar(clienteId, reservas.get(numero - 1).id());
    return "Listo, cancelé tu reserva del %s. ¡Te esperamos otro día!"
        .formatted(FormatoAsistente.diaYHora(cancelada.fechaHoraInicio()));
  }

  private String enumerarReservas(List<ReservaDto> reservas) {
    List<String> lineas = new ArrayList<>();
    for (int i = 0; i < reservas.size(); i++) {
      ReservaDto r = reservas.get(i);
      lineas.add(
          "%d. %s, %s"
              .formatted(
                  i + 1,
                  herramientas.nombreServicio(r.servicioId()),
                  FormatoAsistente.diaYHora(r.fechaHoraInicio())));
    }
    return String.join("\n", lineas);
  }

  private String saludo(List<ServicioDto> servicios) {
    return ("¡Hola! 👋 Soy el asistente %s. Puedo darte precios, buscarte un horario y"
            + " agendarte. Por ejemplo: \"quiero un %s mañana a las 3\".")
        .formatted(
            FormatoAsistente.delNegocio(herramientas.vertical()),
            servicios.getFirst().nombre().toLowerCase());
  }

  private static String textoServicios(List<ServicioDto> servicios) {
    return servicios.stream()
        .map(
            s ->
                "• %s: %s (%s)"
                    .formatted(
                        s.nombre(),
                        FormatoAsistente.precio(s.precio()),
                        FormatoAsistente.duracion(s.duracionEstimadaMinutos())))
        .collect(Collectors.joining("\n"));
  }

  /**
   * Horarios libres como rangos: "8:00 a.m. a 9:00 a.m., 11:00 a.m. a 5:30 p.m.". Dos horarios
   * seguidos (a {@value #PASO_MINUTOS} min o menos) quedan en el mismo rango.
   */
  public static String listaHoras(List<Instant> libres) {
    List<String> rangos = new ArrayList<>();
    Instant inicio = libres.getFirst();
    Instant anterior = inicio;
    for (Instant actual : libres.subList(1, libres.size())) {
      if (actual.isAfter(anterior.plusSeconds(PASO_MINUTOS * 60L))) {
        rangos.add(rango(inicio, anterior));
        inicio = actual;
      }
      anterior = actual;
    }
    rangos.add(rango(inicio, anterior));
    return String.join(", ", rangos);
  }

  private static String rango(Instant desde, Instant hasta) {
    return desde.equals(hasta)
        ? FormatoAsistente.hora(desde)
        : FormatoAsistente.hora(desde) + " a " + FormatoAsistente.hora(hasta);
  }

  // ---- Entender el texto ----

  /** El servicio cuyas palabras distintivas aparecen en el texto (la mayor coincidencia gana). */
  static Optional<ServicioDto> servicioMencionado(String texto, List<ServicioDto> servicios) {
    Set<String> palabras = new HashSet<>(Arrays.asList(texto.split("\\W+")));
    ServicioDto mejor = null;
    int mejorPuntaje = 0;
    for (ServicioDto s : servicios) {
      int puntaje = 0;
      for (String p : normalizar(s.nombre()).split("\\W+")) {
        if (!PALABRAS_GENERICAS.contains(p) && p.length() > 2 && palabras.contains(p)) {
          puntaje++;
        }
      }
      if (puntaje > mejorPuntaje) {
        mejor = s;
        mejorPuntaje = puntaje;
      }
    }
    return Optional.ofNullable(mejor);
  }

  Optional<LocalDate> fechaMencionada(String texto) {
    LocalDate hoy = LocalDate.now(reloj.withZone(FormatoAsistente.ZONA));
    if (texto.contains("pasado manana")) {
      return Optional.of(hoy.plusDays(2));
    }
    // "mañana" es un día, salvo "en la mañana" / "por la mañana" (la jornada).
    if (MANANA_DIA.matcher(texto).find()) {
      return Optional.of(hoy.plusDays(1));
    }
    if (Pattern.compile("\\bhoy\\b").matcher(texto).find()) {
      return Optional.of(hoy);
    }
    for (Map.Entry<String, DayOfWeek> dia : DIAS.entrySet()) {
      if (Pattern.compile("\\b" + dia.getKey() + "\\b").matcher(texto).find()) {
        return Optional.of(hoy.with(TemporalAdjusters.next(dia.getValue())));
      }
    }
    Matcher numerica = FECHA_NUMERICA.matcher(texto);
    if (numerica.find()) {
      try {
        LocalDate candidata =
            LocalDate.of(
                hoy.getYear(),
                Integer.parseInt(numerica.group(2)),
                Integer.parseInt(numerica.group(1)));
        return Optional.of(candidata.isBefore(hoy) ? candidata.plusYears(1) : candidata);
      } catch (DateTimeException e) {
        return Optional.empty();
      }
    }
    return Optional.empty();
  }

  /**
   * Una hora solo cuenta si se ve como hora: "a las 3", "las 10", "3pm", "15:30". Sin am/pm, de 1 a
   * 6 se entiende de la tarde (nadie lava el carro a las 3 de la madrugada), igual que "en la
   * tarde".
   */
  static Optional<LocalTime> horaMencionada(String texto) {
    Matcher m = HORA.matcher(texto);
    while (m.find()) {
      String completo = m.group(0);
      boolean pareceHora = completo.contains("las ") || m.group(2) != null || m.group(3) != null;
      if (!pareceHora) {
        continue;
      }
      int hora = Integer.parseInt(m.group(1));
      int minutos = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
      String sufijo = m.group(3);
      if (hora > 23 || minutos > 59) {
        continue;
      }
      boolean tarde =
          (sufijo != null && sufijo.startsWith("p"))
              || texto.contains("tarde")
              || (sufijo == null && hora >= 1 && hora <= 6);
      if (tarde && hora < 12) {
        hora += 12;
      }
      if (sufijo != null && sufijo.startsWith("a") && hora == 12) {
        hora = 0;
      }
      return Optional.of(LocalTime.of(hora, minutos));
    }
    return Optional.empty();
  }

  private static <T> Optional<T> buscarEnOrden(
      String actual,
      List<String> anteriores,
      java.util.function.Function<String, Optional<T>> buscar) {
    Optional<T> enActual = buscar.apply(actual);
    if (enActual.isPresent()) {
      return enActual;
    }
    for (String anterior : anteriores) {
      Optional<T> encontrado = buscar.apply(anterior);
      if (encontrado.isPresent()) {
        return encontrado;
      }
    }
    return Optional.empty();
  }

  /** Mensajes del cliente sin el actual, del más reciente al más antiguo. */
  private static List<String> mensajesAnterioresDelCliente(List<MensajeChat> historial) {
    List<String> anteriores =
        new ArrayList<>(
            historial.stream()
                .filter(MensajeChat::esDelCliente)
                .map(m -> normalizar(m.texto()))
                .toList());
    Collections.reverse(anteriores);
    return anteriores;
  }

  private static boolean contieneAlguna(String texto, String... fragmentos) {
    for (String f : fragmentos) {
      if (texto.contains(f)) {
        return true;
      }
    }
    return false;
  }

  /** Minúsculas y sin tildes: "Mañana" y "manana" son lo mismo. */
  static String normalizar(String texto) {
    String sinTildes =
        Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
    return sinTildes.toLowerCase().strip();
  }

  private static String capitalizar(String texto) {
    return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
  }
}
