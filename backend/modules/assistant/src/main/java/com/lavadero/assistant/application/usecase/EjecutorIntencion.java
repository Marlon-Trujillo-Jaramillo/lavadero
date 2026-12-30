package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.shared.application.exception.ApplicationException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Hace lo que pide una {@link Intencion} sobre el negocio (consultas, reservas, cancelaciones) y
 * redacta la respuesta con las plantillas. La comparten el modelo y las reglas: mismas
 * validaciones, mismos textos.
 */
@Component
public class EjecutorIntencion {

  private static final int PASO_MINUTOS = 30;

  private final HerramientasLavadero herramientas;

  public EjecutorIntencion(HerramientasLavadero herramientas) {
    this.herramientas = herramientas;
  }

  public String actuar(UUID clienteId, Intencion intencion) {
    try {
      return actuarSinErrores(clienteId, intencion);
    } catch (ApplicationException e) {
      return sinCompletar(e);
    }
  }

  /** "¿Confirmas…?" de la reserva próxima que empieza en {@code inicio} (la eligió el grafo). */
  public String pedirConfirmacionCancelar(UUID clienteId, LocalDateTime inicio) {
    try {
      List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
      return porInicio(reservas, inicio)
          .map(this::textoConfirmacionCancelar)
          .orElseGet(() -> reservaNoEncontrada(reservas));
    } catch (ApplicationException e) {
      return sinCompletar(e);
    }
  }

  private String textoConfirmacionCancelar(ReservaDto reserva) {
    return "¿Confirmas que cancelo tu reserva del %s (%s)? Responde sí o no."
        .formatted(
            FormatoAsistente.diaYHora(reserva.fechaHoraInicio()),
            herramientas.nombreServicio(reserva.servicioId()));
  }

  /**
   * Cancela por inicio, no por número: entre la pregunta y el "sí" la lista pudo cambiar. Solo
   * cancela si {@code ultimaPregunta} (el último turno firmado del asistente) es justo el
   * "¿Confirmas …?" de esa reserva; si no, vuelve a preguntar. Así ni un error del grafo cancela
   * sin confirmar.
   */
  public String cancelarPorInicio(UUID clienteId, LocalDateTime inicio, String ultimaPregunta) {
    try {
      List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
      Optional<ReservaDto> reserva = porInicio(reservas, inicio);
      if (reserva.isEmpty()) {
        return reservaNoEncontrada(reservas);
      }
      String pregunta = textoConfirmacionCancelar(reserva.get());
      return pregunta.equals(ultimaPregunta) ? cancelar(clienteId, reserva.get()) : pregunta;
    } catch (ApplicationException e) {
      return sinCompletar(e);
    }
  }

  private static Optional<ReservaDto> porInicio(List<ReservaDto> reservas, LocalDateTime inicio) {
    return reservas.stream()
        .filter(
            r -> r.fechaHoraInicio().atZone(FormatoAsistente.ZONA).toLocalDateTime().equals(inicio))
        .findFirst();
  }

  public static String sinCompletar(ApplicationException e) {
    return "Disculpa, no pude completar eso: " + e.getMessage() + ". ¿Probamos con otro horario?";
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
      case GRACIAS -> {
        return "¡Con mucho gusto! Aquí estoy para lo que necesites.";
      }
      default -> {
        // Las demás acciones usan el catálogo.
      }
    }
    List<ServicioDto> servicios = herramientas.servicios();
    if (servicios.isEmpty()) {
      return "Qué pena, en este momento no tenemos servicios disponibles para reservar. Alguien del"
          + " equipo te escribirá muy pronto.";
    }
    Optional<ServicioDto> servicio = servicioPorNombre(servicios, intencion.servicio());
    return switch (intencion.accion()) {
      case SERVICIOS ->
          servicio.isPresent()
              ? textoPrecio(servicio.get())
              : textoServicios(servicios) + "\n\n¿Cuál te gustaría y para qué día?";
      case SALUDO -> saludo(servicios);
      case CONSEJO -> AconsejadorServicios.plantilla(servicios);
        // PREGUNTA la responde ResponderPregunta antes de llegar aquí; si llegara, como OTRA.
      case OTRA, PREGUNTA ->
          "Eso prefiero que lo vea alguien del equipo; te escribirá muy pronto. Mientras tanto, te"
              + " cuento nuestros servicios:\n"
              + textoServicios(servicios);
      case RESERVAR ->
          servicio.isPresent() && intencion.fecha() != null && intencion.hora() != null
              ? reservar(clienteId, servicio.get(), intencion.fecha(), intencion.hora())
              : pedirLoQueFalta(servicios, servicio, intencion);
      default -> pedirLoQueFalta(servicios, servicio, intencion);
    };
  }

  /** Preguntó por un servicio: su precio del catálogo, no la lista entera. */
  private static String textoPrecio(ServicioDto servicio) {
    return "%s cuesta %s y toma unos %d minutos. ¿Para qué día te gustaría?"
        .formatted(
            servicio.nombre(),
            FormatoAsistente.precio(servicio.precio()),
            servicio.duracionEstimadaMinutos());
  }

  /** ACLARAR y HORARIOS: pregunta el dato que falta o, si ya están servicio y día, la hora. */
  private String pedirLoQueFalta(
      List<ServicioDto> servicios, Optional<ServicioDto> servicio, Intencion intencion) {
    if (servicio.isEmpty()) {
      return "¡Con mucho gusto te agendo! ¿Qué servicio te gustaría?\n\n"
          + textoServicios(servicios);
    }
    if (intencion.fecha() == null) {
      return "Perfecto, %s (%s). ¿Qué día te queda bien? Puedes decirme \"hoy\", \"mañana\" o un día de la semana."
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
    Instant pedido = fecha.atTime(hora).atZone(FormatoAsistente.ZONA).toInstant();
    // Un "sí" después de "¡Listo! Quedaste agendado" vuelve a pedir lo mismo: se confirma la que ya
    // tiene (spec 032). Va antes de mirar el cupo: con capacidad > 1 el horario sigue libre y la
    // reserva se duplicaría.
    Optional<ReservaDto> yaLaTiene =
        herramientas.proximasReservas(clienteId).stream()
            .filter(r -> r.servicioId().equals(servicio.id()))
            .filter(r -> r.fechaHoraInicio().equals(pedido))
            .findFirst();
    if (yaLaTiene.isPresent()) {
      return "No te preocupes, ya quedaste agendado:\n%s\n%s\nPrecio: %s\n\nTe esperamos."
          .formatted(
              servicio.nombre(),
              capitalizar(FormatoAsistente.diaYHora(yaLaTiene.get().fechaHoraInicio())),
              FormatoAsistente.precio(yaLaTiene.get().precio()));
    }
    List<Instant> libres = herramientas.horariosLibres(servicio.id(), fecha, null);
    if (!libres.contains(pedido)) {
      return "Qué pena, a las %s no tengo cupo para %s el %s. %s"
          .formatted(
              FormatoAsistente.hora(pedido),
              servicio.nombre(),
              FormatoAsistente.dia(fecha),
              libres.isEmpty()
                  ? "Ese día ya no quedan horarios. ¿Te sirve otro día?"
                  : "Estos horarios sí están libres:\n"
                      + listaHoras(libres)
                      + "\n¿Cuál te queda mejor?");
    }
    ReservaDto reserva =
        herramientas.reservar(clienteId, servicio.id(), LocalDateTime.of(fecha, hora), null);
    return "¡Listo! Quedaste agendado:\n%s\n%s\nPrecio: %s\n\nTe esperamos. Si necesitas cancelar, solo escríbeme \"cancelar\"."
        .formatted(
            servicio.nombre(),
            capitalizar(FormatoAsistente.diaYHora(reserva.fechaHoraInicio())),
            FormatoAsistente.precio(reserva.precio()));
  }

  private String textoHorarios(ServicioDto servicio, LocalDate fecha) {
    List<Instant> libres = herramientas.horariosLibres(servicio.id(), fecha, null);
    if (libres.isEmpty()) {
      return "Qué pena, el %s ya no tengo horarios para %s. ¿Te sirve otro día?"
          .formatted(FormatoAsistente.dia(fecha), servicio.nombre());
    }
    return "Para %s el %s tengo libre:\n%s\n¿A qué hora te gustaría?"
        .formatted(servicio.nombre(), FormatoAsistente.dia(fecha), listaHoras(libres));
  }

  private String textoMisReservas(UUID clienteId) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (reservas.isEmpty()) {
      return "Por ahora no tienes reservas próximas. ¿Te gustaría agendar una?";
    }
    return "Estas son tus próximas reservas:\n" + enumerarReservas(reservas);
  }

  private String listarParaCancelar(UUID clienteId) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (reservas.isEmpty()) {
      return "No tienes reservas próximas para cancelar.";
    }
    return "Claro. ¿Cuál quieres cancelar? Escríbeme \"cancelar\" y el número:\n"
        + enumerarReservas(reservas);
  }

  private String cancelarPorNumero(UUID clienteId, int numero) {
    List<ReservaDto> reservas = herramientas.proximasReservas(clienteId);
    if (numero < 1 || numero > reservas.size()) {
      return reservaNoEncontrada(reservas);
    }
    return cancelar(clienteId, reservas.get(numero - 1));
  }

  private String cancelar(UUID clienteId, ReservaDto reserva) {
    ReservaDto cancelada = herramientas.cancelar(clienteId, reserva.id());
    return "Listo, cancelé tu reserva del %s. ¡Te esperamos otro día!"
        .formatted(FormatoAsistente.diaYHora(cancelada.fechaHoraInicio()));
  }

  private String reservaNoEncontrada(List<ReservaDto> reservas) {
    return reservas.isEmpty()
        ? "No tienes reservas próximas para cancelar."
        : "No encuentro esa reserva. Estas son las tuyas:\n" + enumerarReservas(reservas);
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
    return ("¡Hola! Qué gusto saludarte. Soy el asistente %s: puedo darte precios, buscarte un"
            + " horario y agendarte. Por ejemplo: \"quiero un %s mañana a las 3\".")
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

  private static String capitalizar(String texto) {
    return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
  }
}
