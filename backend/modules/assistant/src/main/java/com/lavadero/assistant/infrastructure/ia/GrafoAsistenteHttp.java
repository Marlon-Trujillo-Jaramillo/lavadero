package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lavadero.assistant.application.port.DecisionGrafo;
import com.lavadero.assistant.application.port.DecisionGrafo.Tipo;
import com.lavadero.assistant.application.port.GrafoAsistente;
import com.lavadero.assistant.application.port.RespuestaIntencion.Uso;
import com.lavadero.assistant.application.port.TurnoModelo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Adaptador HTTP al grafo; cualquier fallo deja disponible el camino actual de Java. */
@Component
@EnableConfigurationProperties(GrafoAsistenteProperties.class)
public class GrafoAsistenteHttp implements GrafoAsistente {

  private static final Logger LOG = LoggerFactory.getLogger(GrafoAsistenteHttp.class);
  private static final DateTimeFormatter FECHA_HORA =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
  private static final int FALLOS_PARA_ABRIR = 3;
  private static final Duration CIRCUITO_ABIERTO = Duration.ofSeconds(60);

  private final GrafoAsistenteProperties propiedades;
  private final ObjectMapper json;
  private final RestClient http;
  private final Clock reloj;
  private int fallosSeguidos;
  private Instant abiertoHasta = Instant.MIN;

  @Autowired
  public GrafoAsistenteHttp(GrafoAsistenteProperties propiedades, ObjectMapper json, Clock reloj) {
    this(propiedades, json, clienteHttp(propiedades), reloj);
  }

  /** Constructor de pruebas: permite simular HTTP y controlar el circuito sin esperas reales. */
  public GrafoAsistenteHttp(
      GrafoAsistenteProperties propiedades, ObjectMapper json, RestClient http, Clock reloj) {
    this.propiedades = propiedades;
    this.json = json;
    this.http = http;
    this.reloj = reloj;
  }

  private static RestClient clienteHttp(GrafoAsistenteProperties propiedades) {
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(propiedades.timeoutSegundos()));
    fabrica.setReadTimeout(Duration.ofSeconds(propiedades.timeoutSegundos()));
    return RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build();
  }

  @Override
  public Optional<DecisionGrafo> decidir(
      String threadId,
      List<TurnoModelo> conversacion,
      List<String> servicios,
      Supplier<List<LocalDateTime>> reservas,
      LocalDateTime ahora) {
    if (!propiedades.configurado() || circuitoAbierto()) {
      return Optional.empty();
    }
    // Fuera del try: un fallo consultando las reservas es de Java, no del grafo (no abre el
    // circuito).
    List<LocalDateTime> proximas = reservas.get();
    try {
      String respuesta =
          http.post()
              .uri("/turno")
              .contentType(MediaType.APPLICATION_JSON)
              .header("X-Grafo-Token", propiedades.token())
              .body(
                  json.writeValueAsString(
                      peticion(threadId, conversacion, servicios, proximas, ahora)))
              .retrieve()
              .body(String.class);
      DecisionGrafo decision = leerDecision(json.readTree(respuesta));
      registrarExito();
      return Optional.of(decision);
    } catch (Exception e) {
      registrarFallo();
      // Sin cuerpo, token ni mensaje de la excepción: solo el tipo de fallo.
      LOG.warn(
          "Asistente: el grafo falló ({}), se usa el camino de Java", e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  private ObjectNode peticion(
      String threadId,
      List<TurnoModelo> conversacion,
      List<String> servicios,
      List<LocalDateTime> reservas,
      LocalDateTime ahora) {
    ObjectNode cuerpo = json.createObjectNode().put("thread_id", threadId);
    ArrayNode mensajes = cuerpo.putArray("mensajes");
    for (TurnoModelo turno : conversacion) {
      ObjectNode mensaje = mensajes.addObject();
      switch (turno) {
        case TurnoModelo.Sistema s -> mensaje.put("role", "system").put("content", s.texto());
        case TurnoModelo.Usuario u -> mensaje.put("role", "user").put("content", u.texto());
        case TurnoModelo.Asistente a -> mensaje.put("role", "assistant").put("content", a.texto());
      }
    }
    ArrayNode catalogo = cuerpo.putArray("servicios");
    servicios.forEach(catalogo::add);
    ArrayNode proximas = cuerpo.putArray("reservas");
    reservas.forEach(reserva -> proximas.add(FECHA_HORA.format(reserva)));
    cuerpo.put("ahora", FECHA_HORA.format(ahora));
    return cuerpo;
  }

  private DecisionGrafo leerDecision(JsonNode respuesta) {
    if (!respuesta.isObject()) {
      throw new IllegalArgumentException("se esperaba un objeto JSON");
    }
    // Los tokens son informativos: si faltan cuentan como cero, no como falla del grafo.
    Uso uso =
        new Uso(
            respuesta.path("uso").path("entrada").asInt(0),
            respuesta.path("uso").path("salida").asInt(0));
    String tipo = texto(respuesta, "tipo");
    return switch (tipo) {
      case "intencion" ->
          new DecisionGrafo(
              Tipo.INTENCION,
              IntencionJson.intencion(respuesta.path("intencion")),
              null,
              null,
              uso);
      case "confirmar_cancelacion" ->
          new DecisionGrafo(
              Tipo.CONFIRMAR_CANCELACION,
              null,
              entero(respuesta, "numeroReserva"),
              inicio(respuesta),
              uso);
      case "cancelacion_confirmada" ->
          new DecisionGrafo(
              Tipo.CANCELACION_CONFIRMADA,
              null,
              entero(respuesta, "numeroReserva"),
              inicio(respuesta),
              uso);
      case "cancelacion_descartada" ->
          new DecisionGrafo(Tipo.CANCELACION_DESCARTADA, null, null, null, uso);
      case "sin_intencion" -> new DecisionGrafo(Tipo.SIN_INTENCION, null, null, null, uso);
      default -> throw new IllegalArgumentException("tipo de decisión desconocido");
    };
  }

  private static int entero(JsonNode nodo, String campo) {
    JsonNode valor = nodo.path(campo);
    if (!valor.isInt()) {
      throw new IllegalArgumentException("se esperaba un entero");
    }
    return valor.asInt();
  }

  private static LocalDateTime inicio(JsonNode nodo) {
    String valor = texto(nodo, "inicio");
    return LocalDateTime.parse(valor, FECHA_HORA);
  }

  private static String texto(JsonNode nodo, String campo) {
    JsonNode valor = nodo.path(campo);
    if (!valor.isTextual() || valor.asText().isBlank()) {
      throw new IllegalArgumentException("se esperaba texto");
    }
    return valor.asText();
  }

  private synchronized boolean circuitoAbierto() {
    return reloj.instant().isBefore(abiertoHasta);
  }

  private synchronized void registrarExito() {
    fallosSeguidos = 0;
    abiertoHasta = Instant.MIN;
  }

  private synchronized void registrarFallo() {
    fallosSeguidos++;
    if (fallosSeguidos >= FALLOS_PARA_ABRIR) {
      abiertoHasta = reloj.instant().plus(CIRCUITO_ABIERTO);
    }
  }
}
