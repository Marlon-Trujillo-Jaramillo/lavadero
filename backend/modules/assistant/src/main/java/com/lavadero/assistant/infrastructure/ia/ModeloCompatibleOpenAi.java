package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lavadero.assistant.application.port.Herramienta;
import com.lavadero.assistant.application.port.LlamadaHerramienta;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.PasoModelo;
import com.lavadero.assistant.application.port.TurnoModelo;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * tools}). Cualquier fallo (sin llave, 429 de cuota, timeout, respuesta rara) devuelve vacío y el
 * caso de uso responde con el motor de reglas: el error no llega al cliente.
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
  public Optional<PasoModelo> siguientePaso(
      List<TurnoModelo> conversacion, List<Herramienta> herramientas) {
    if (!propiedades.configurada()) {
      return Optional.empty();
    }
    try {
      String respuesta =
          http.post()
              .uri("/chat/completions")
              .contentType(MediaType.APPLICATION_JSON)
              .header("Authorization", "Bearer " + propiedades.apiKey())
              .body(json.writeValueAsString(peticion(conversacion, herramientas)))
              .retrieve()
              .body(String.class);
      return Optional.of(leerPaso(json.readTree(respuesta)));
    } catch (Exception e) {
      // Sin el cuerpo ni la llave en el log: solo el tipo de fallo.
      LOG.warn(
          "Asistente: el modelo no respondió ({}), se usa el motor de reglas",
          e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  ObjectNode peticion(List<TurnoModelo> conversacion, List<Herramienta> herramientas) {
    ObjectNode cuerpo = json.createObjectNode();
    cuerpo.put("model", propiedades.modelo());
    cuerpo.put("temperature", 0.2);
    ArrayNode mensajes = cuerpo.putArray("messages");
    for (TurnoModelo turno : conversacion) {
      ObjectNode m = mensajes.addObject();
      switch (turno) {
        case TurnoModelo.Sistema s -> m.put("role", "system").put("content", s.texto());
        case TurnoModelo.Usuario u -> m.put("role", "user").put("content", u.texto());
        case TurnoModelo.Asistente a -> {
          m.put("role", "assistant").put("content", a.texto() == null ? "" : a.texto());
          if (!a.llamadas().isEmpty()) {
            ArrayNode llamadas = m.putArray("tool_calls");
            for (LlamadaHerramienta l : a.llamadas()) {
              ObjectNode llamada = llamadas.addObject();
              llamada.put("id", l.id()).put("type", "function");
              llamada
                  .putObject("function")
                  .put("name", l.nombre())
                  .put("arguments", json.valueToTree(l.argumentos()).toString());
            }
          }
        }
        case TurnoModelo.ResultadoHerramienta r ->
            m.put("role", "tool").put("tool_call_id", r.idLlamada()).put("content", r.contenido());
      }
    }
    ArrayNode tools = cuerpo.putArray("tools");
    for (Herramienta h : herramientas) {
      ObjectNode funcion = tools.addObject().put("type", "function").putObject("function");
      funcion.put("name", h.nombre()).put("description", h.descripcion());
      ObjectNode parametros = funcion.putObject("parameters").put("type", "object");
      ObjectNode propiedadesJson = parametros.putObject("properties");
      h.parametros()
          .forEach(
              (nombre, descripcion) ->
                  propiedadesJson
                      .putObject(nombre)
                      .put("type", "string")
                      .put("description", descripcion));
      ArrayNode requeridos = parametros.putArray("required");
      h.requeridos().forEach(requeridos::add);
    }
    cuerpo.put("tool_choice", "auto");
    return cuerpo;
  }

  PasoModelo leerPaso(JsonNode respuesta) {
    JsonNode mensaje = respuesta.path("choices").path(0).path("message");
    if (mensaje.isMissingNode()) {
      throw new IllegalStateException("respuesta sin choices");
    }
    String texto = mensaje.path("content").isTextual() ? mensaje.path("content").asText() : null;
    List<LlamadaHerramienta> llamadas = new ArrayList<>();
    for (JsonNode llamada : mensaje.path("tool_calls")) {
      JsonNode funcion = llamada.path("function");
      llamadas.add(
          new LlamadaHerramienta(
              llamada.path("id").asText(),
              funcion.path("name").asText(),
              argumentos(funcion.path("arguments").asText("{}"))));
    }
    JsonNode uso = respuesta.path("usage");
    return new PasoModelo(
        texto,
        llamadas,
        new PasoModelo.Uso(
            uso.path("prompt_tokens").asInt(), uso.path("completion_tokens").asInt()));
  }

  private Map<String, String> argumentos(String crudo) {
    Map<String, String> argumentos = new LinkedHashMap<>();
    try {
      json.readTree(crudo.isBlank() ? "{}" : crudo)
          .fields()
          .forEachRemaining(e -> argumentos.put(e.getKey(), e.getValue().asText()));
    } catch (Exception e) {
      // Argumentos ilegibles: la herramienta responderá "falta X" y el modelo puede corregir.
    }
    return argumentos;
  }
}
