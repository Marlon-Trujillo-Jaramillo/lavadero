package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adaptador a una API de chat compatible con OpenAI ({@code POST /chat/completions} con {@code
 * response_format} {@code json_schema} estricto): el modelo solo devuelve la {@link Intencion}, con
 * el servicio restringido a los nombres del catálogo. Cualquier fallo (sin llave, 429 de cuota,
 * timeout, respuesta rara) devuelve vacío y el caso de uso responde con el motor de reglas: el
 * error no llega al cliente.
 */
@Component
@EnableConfigurationProperties(AsistenteIaProperties.class)
public class ModeloCompatibleOpenAi implements ModeloConversacional {

  private static final Logger LOG = LoggerFactory.getLogger(ModeloCompatibleOpenAi.class);

  private final AsistenteIaProperties propiedades;
  private final ObjectMapper json;
  private final RestClient http;

  @Autowired
  public ModeloCompatibleOpenAi(AsistenteIaProperties propiedades, ObjectMapper json) {
    this(propiedades, json, clienteHttp(propiedades));
  }

  /** Lo usa el evaluador para grabar y reproducir respuestas sin cambiar el adaptador real. */
  public ModeloCompatibleOpenAi(
      AsistenteIaProperties propiedades, ObjectMapper json, RestClient http) {
    this.propiedades = propiedades;
    this.json = json;
    this.http = http;
  }

  private static RestClient clienteHttp(AsistenteIaProperties propiedades) {
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(5));
    fabrica.setReadTimeout(Duration.ofSeconds(propiedades.timeoutSegundos()));
    return RestClient.builder().baseUrl(propiedades.baseUrl()).requestFactory(fabrica).build();
  }

  @Override
  public Optional<RespuestaIntencion> intencion(
      List<TurnoModelo> conversacion, List<String> nombresServicios) {
    if (!propiedades.configurada()) {
      return Optional.empty();
    }
    try {
      String respuesta =
          http.post()
              .uri("/chat/completions")
              .contentType(MediaType.APPLICATION_JSON)
              .header("Authorization", "Bearer " + propiedades.apiKey())
              .body(json.writeValueAsString(peticion(conversacion, nombresServicios)))
              .retrieve()
              .body(String.class);
      return Optional.of(leerIntencion(json.readTree(respuesta)));
    } catch (Exception e) {
      // Sin el cuerpo ni la llave en el log: solo el tipo de fallo.
      LOG.warn(
          "Asistente: el modelo no respondió ({}), se usa el motor de reglas",
          e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  ObjectNode peticion(List<TurnoModelo> conversacion, List<String> nombresServicios) {
    ObjectNode cuerpo = json.createObjectNode();
    cuerpo.put("model", propiedades.modelo());
    cuerpo.put("temperature", 0);
    ArrayNode mensajes = cuerpo.putArray("messages");
    for (TurnoModelo turno : conversacion) {
      ObjectNode m = mensajes.addObject();
      switch (turno) {
        case TurnoModelo.Sistema s -> m.put("role", "system").put("content", s.texto());
        case TurnoModelo.Usuario u -> m.put("role", "user").put("content", u.texto());
        case TurnoModelo.Asistente a -> m.put("role", "assistant").put("content", a.texto());
      }
    }
    ObjectNode formato = cuerpo.putObject("response_format").put("type", "json_schema");
    ObjectNode esquema =
        formato.putObject("json_schema").put("name", "intencion").put("strict", true);
    esquema.set("schema", esquema(nombresServicios));
    return cuerpo;
  }

  /**
   * Con {@code strict} todos los campos van en {@code required}, los opcionales admiten null y no
   * se aceptan campos extra. El servicio es un enum con los nombres del catálogo.
   */
  ObjectNode esquema(List<String> nombresServicios) {
    ObjectNode esquema = json.createObjectNode().put("type", "object");
    ObjectNode props = esquema.putObject("properties");
    ArrayNode acciones = props.putObject("accion").put("type", "string").putArray("enum");
    accionesDelModelo().forEach(a -> acciones.add(clave(a)));
    ObjectNode servicio = props.putObject("servicio");
    servicio.putArray("type").add("string").add("null");
    ArrayNode nombres = servicio.putArray("enum");
    nombresServicios.forEach(nombres::add);
    nombres.addNull();
    props.putObject("fecha").putArray("type").add("string").add("null");
    props.putObject("hora").putArray("type").add("string").add("null");
    props.putObject("numero_reserva").putArray("type").add("integer").add("null");
    ArrayNode requeridos = esquema.putArray("required");
    props.fieldNames().forEachRemaining(requeridos::add);
    esquema.put("additionalProperties", false);
    return esquema;
  }

  RespuestaIntencion leerIntencion(JsonNode respuesta) {
    JsonNode contenido = respuesta.path("choices").path(0).path("message").path("content");
    if (!contenido.isTextual()) {
      throw new IllegalStateException("respuesta sin contenido");
    }
    JsonNode uso = respuesta.path("usage");
    RespuestaIntencion.Uso tokens =
        new RespuestaIntencion.Uso(
            uso.path("prompt_tokens").asInt(), uso.path("completion_tokens").asInt());
    String texto = contenido.asText();
    try {
      return RespuestaIntencion.leida(texto, intencion(json.readTree(texto)), tokens);
    } catch (Exception e) {
      return RespuestaIntencion.ilegible(
          texto, "El JSON no se pudo leer: " + e.getMessage(), tokens);
    }
  }

  private static Intencion intencion(JsonNode nodo) throws DateTimeParseException {
    if (!nodo.isObject()) {
      throw new IllegalArgumentException("se esperaba un objeto JSON");
    }
    String clave = texto(nodo, "accion");
    Accion accion =
        accionesDelModelo().stream()
            .filter(a -> clave(a).equals(clave))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("acción desconocida: " + clave));
    String fecha = texto(nodo, "fecha");
    String hora = texto(nodo, "hora");
    JsonNode numero = nodo.path("numero_reserva");
    if (!numero.isNull() && !numero.isMissingNode() && !numero.isInt()) {
      throw new IllegalArgumentException("numero_reserva debe ser un entero");
    }
    return new Intencion(
        accion,
        texto(nodo, "servicio"),
        fecha == null ? null : LocalDate.parse(fecha),
        hora == null ? null : LocalTime.parse(hora),
        numero.isInt() ? numero.asInt() : null);
  }

  /** Las acciones que el modelo puede elegir, en el orden del esquema. */
  private static List<Accion> accionesDelModelo() {
    return Arrays.stream(Accion.values()).filter(a -> a != Accion.SALUDO).toList();
  }

  /** La clave JSON de una acción: su nombre en minúsculas ("mis_reservas"). */
  private static String clave(Accion accion) {
    return accion.name().toLowerCase(Locale.ROOT);
  }

  private static String texto(JsonNode nodo, String campo) {
    JsonNode valor = nodo.path(campo);
    return valor.isTextual() && !valor.asText().isBlank() ? valor.asText().strip() : null;
  }
}
