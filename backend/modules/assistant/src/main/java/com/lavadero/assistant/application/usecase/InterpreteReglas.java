package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.catalog.application.dto.ServicioDto;
import java.text.Normalizer;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Entiende lo básico de un mensaje en español (servicio, día, hora, "mis reservas", "cancelar") y
 * lo devuelve como {@link Intencion}. Es el respaldo sin IA y sin costo: lo usa el caso de uso
 * cuando no hay modelo configurado, se agotó la cuota o el modelo falla.
 *
 * <p>No guarda estado: completa lo que falta (servicio, día u hora) leyendo los mensajes anteriores
 * del cliente, del más reciente al más antiguo.
 */
@Component
public class InterpreteReglas {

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

  public InterpreteReglas(HerramientasLavadero herramientas, Clock reloj) {
    this.herramientas = herramientas;
    this.reloj = reloj;
  }

  /** Lo que hoy entienden las reglas de un mensaje, completando con lo que dijo antes. */
  /**
   * Preguntas que responde la base de conocimiento (spec 029). Van antes de "cancel": "¿cuál es la
   * política de cancelación?" pregunta por la regla, no pide cancelar.
   */
  static final String[] PALABRAS_PREGUNTA = {
    "politica",
    "multa",
    "garantia",
    "parqueadero",
    "wifi",
    "nequi",
    "daviplata",
    "tarjeta",
    "factura",
    "propina",
    "tolerancia",
    "llego tarde",
    "llegar tarde",
    "despues del",
    "despues de la",
    "cuidado",
    "irrit",
    "se demora",
    "cuanto dura",
    "cuanto tarda",
    "anticipo"
  };

  /**
   * Un mensaje que es SOLO un saludo ("hola, buenas tardes") o SOLO un agradecimiento ("listo, mil
   * gracias") no necesita al modelo (spec 032): sin la acción de saludo en su esquema, lo
   * clasificaba como "otra". Basta una palabra fuera de estas listas para que no sea cortesía.
   */
  public Optional<Intencion> cortesia(String mensaje, List<MensajeChat> historial) {
    List<String> palabras =
        Arrays.stream(normalizar(mensaje).split("[^\\p{L}]+")).filter(p -> !p.isEmpty()).toList();
    if (palabras.isEmpty()) {
      return Optional.empty();
    }
    // "sí" / "ok" justo después de "¡Listo! Quedaste agendado": cierre, no un pedido nuevo. El
    // modelo lo tomaba como reservar otra vez o como volver a empezar.
    if (AFIRMACION.containsAll(palabras) && recienAgendado(historial)) {
      return Optional.of(Intencion.de(Accion.GRACIAS));
    }
    if (!PALABRAS_CORTESIA.containsAll(palabras)) {
      return Optional.empty();
    }
    if (palabras.contains("gracias")) {
      // "listo, gracias" a "¿Confirmas que cancelo…?" es un sí, no una despedida: lo resuelve el
      // camino normal. Un "gracias" a secas sí es cortesía aunque haya una pregunta pendiente.
      if (!SOLO_GRACIAS.containsAll(palabras) && ultimoDelAsistente(historial).contains("?")) {
        return Optional.empty();
      }
      return Optional.of(Intencion.de(Accion.GRACIAS));
    }
    return palabras.stream().anyMatch(NUCLEO_SALUDO::contains)
        ? Optional.of(Intencion.de(Accion.SALUDO))
        : Optional.empty();
  }

  /**
   * El último mensaje del asistente (firmado: el historial ya viene filtrado) confirmó una reserva.
   */
  private static boolean recienAgendado(List<MensajeChat> historial) {
    return ultimoDelAsistente(historial).contains("quedaste agendado");
  }

  /** Último mensaje del asistente, normalizado; vacío si aún no ha hablado. */
  private static String ultimoDelAsistente(List<MensajeChat> historial) {
    for (int i = historial.size() - 1; i >= 0; i--) {
      if (!historial.get(i).esDelCliente()) {
        return normalizar(historial.get(i).texto());
      }
    }
    return "";
  }

  private static final Set<String> SOLO_GRACIAS =
      Set.of("gracias", "muchas", "mil", "muy", "amable");

  private static final Set<String> AFIRMACION =
      Set.of(
          "si",
          "ok",
          "okay",
          "dale",
          "listo",
          "vale",
          "perfecto",
          "bueno",
          "super",
          "genial",
          "excelente",
          "chevere",
          "de",
          "acuerdo",
          "entendido",
          "claro");
  private static final Set<String> NUCLEO_SALUDO =
      Set.of("hola", "holi", "ola", "buenas", "buenos", "buen", "saludos", "hey");
  private static final Set<String> PALABRAS_CORTESIA =
      Set.of(
          "hola",
          "holi",
          "ola",
          "buenas",
          "buenos",
          "buen",
          "saludos",
          "hey",
          "dia",
          "dias",
          "tardes",
          "noches",
          "que",
          "tal",
          "como",
          "estas",
          "esta",
          "estan",
          "va",
          "todo",
          "bien",
          "muy",
          "gracias",
          "muchas",
          "mil",
          "amable",
          "listo",
          "ok",
          "okay",
          "vale",
          "perfecto",
          "super",
          "genial",
          "excelente",
          "chevere",
          "dale",
          "bueno");

  /** Pide una recomendación (spec 033); con día u hora es un pedido de horario. */
  static final String[] PALABRAS_CONSEJO = {
    "recomien",
    "conviene",
    "cual es mejor",
    "cual seria mejor",
    "diferencia",
    "que me sirve",
    "aconse"
  };

  public Intencion interpretar(String mensaje, List<MensajeChat> historial) {
    String actual = normalizar(mensaje);
    List<String> anteriores = mensajesAnterioresDelCliente(historial);

    Matcher cancelarNumero = CANCELAR_NUMERO.matcher(actual);
    if (cancelarNumero.find()) {
      return new Intencion(
          Accion.CANCELAR, null, null, null, Integer.parseInt(cancelarNumero.group(1)));
    }
    // Con fecha u hora es un pedido de reserva ("pago con tarjeta mañana a las 3"), no una
    // pregunta.
    if (contieneAlguna(actual, PALABRAS_PREGUNTA)
        && fechaMencionada(actual).isEmpty()
        && horaMencionada(actual).isEmpty()) {
      return Intencion.de(Accion.PREGUNTA);
    }
    if (actual.contains("cancel")) {
      return Intencion.de(Accion.CANCELAR);
    }
    if (contieneAlguna(actual, PALABRAS_CONSEJO)
        && fechaMencionada(actual).isEmpty()
        && horaMencionada(actual).isEmpty()) {
      return Intencion.de(Accion.CONSEJO);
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
    if (preguntaPrecios && nombre != null && fecha.isEmpty() && hora.isEmpty()) {
      return new Intencion(Accion.SERVICIOS, nombre, null, null, null);
    }
    LocalDate dia = fecha.orElse(null);
    if (nombre == null || dia == null) {
      return new Intencion(Accion.ACLARAR, nombre, dia, hora.orElse(null), null);
    }
    return hora.isEmpty()
        ? new Intencion(Accion.HORARIOS, nombre, dia, null, null)
        : new Intencion(Accion.RESERVAR, nombre, dia, hora.get(), null);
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
}
