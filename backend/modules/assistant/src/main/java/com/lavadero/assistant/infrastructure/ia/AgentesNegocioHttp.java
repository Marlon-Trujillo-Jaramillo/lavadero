package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lavadero.assistant.application.port.AgentesNegocio;
import com.lavadero.assistant.application.port.RespuestaArea;
import com.lavadero.assistant.application.port.RutaNegocio;
import com.lavadero.assistant.application.port.UsoNegocio;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FotoNegocio;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adaptador HTTP al supervisor y los trabajadores del negocio (spec 031). Cualquier fallo devuelve
 * vacío y el caso de uso responde con reglas y plantillas; en el log nunca va la pregunta.
 */
@Component
@EnableConfigurationProperties(GrafoAsistenteProperties.class)
public class AgentesNegocioHttp implements AgentesNegocio {

  private static final Logger LOG = LoggerFactory.getLogger(AgentesNegocioHttp.class);
  private static final DateTimeFormatter FECHA_HORA =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
  private static final int FALLOS_PARA_ABRIR = 3;
  private static final Duration CIRCUITO_ABIERTO = Duration.ofSeconds(60);

  private final GrafoAsistenteProperties propiedades;
  private final ObjectMapper json;
  private final RestClient http;
  private final Clock reloj;
  private final String motor;
  private int fallosSeguidos;
  private Instant abiertoHasta = Instant.MIN;

  @Autowired
  public AgentesNegocioHttp(
      GrafoAsistenteProperties propiedades,
      ObjectMapper json,
      Clock reloj,
      @Value("${lavadero.asistente.negocio.motor:langgraph}") String motor) {
    this(propiedades, json, clienteHttp(propiedades), reloj, motor);
  }

  /** Constructor de pruebas: permite simular HTTP y controlar el circuito sin esperas reales. */
  public AgentesNegocioHttp(
      GrafoAsistenteProperties propiedades,
      ObjectMapper json,
      RestClient http,
      Clock reloj,
      String motor) {
    this.propiedades = propiedades;
    this.json = json;
    this.http = http;
    this.reloj = reloj;
    this.motor = motor;
  }

  private static RestClient clienteHttp(GrafoAsistenteProperties propiedades) {
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(propiedades.timeoutSegundos()));
    fabrica.setReadTimeout(Duration.ofSeconds(propiedades.timeoutSegundos()));
    return RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build();
  }

  @Override
  public Optional<RutaNegocio> ruta(String pregunta) {
    ObjectNode cuerpo = json.createObjectNode().put("pregunta", pregunta).put("motor", motor);
    return llamar("/negocio/ruta", cuerpo, this::leerRuta);
  }

  @Override
  public Optional<Respuestas> responder(
      String pregunta, FotoNegocio foto, Set<AreaNegocio> areas, LocalDateTime ahora) {
    ObjectNode cuerpo = json.createObjectNode().put("pregunta", pregunta);
    cuerpo.put("ahora", FECHA_HORA.format(ahora)).put("motor", motor);
    ObjectNode fotos = cuerpo.putObject("fotos");
    for (AreaNegocio area : AreaNegocio.values()) {
      if (areas.contains(area)) {
        fotos.set(area.clave(), foto(area, foto));
      }
    }
    return llamar("/negocio/responder", cuerpo, this::leerRespuestas);
  }

  private <T> Optional<T> llamar(String ruta, ObjectNode cuerpo, Lector<T> lector) {
    if (!propiedades.configurado() || circuitoAbierto()) {
      return Optional.empty();
    }
    try {
      String respuesta =
          http.post()
              .uri(ruta)
              .contentType(MediaType.APPLICATION_JSON)
              .header("X-Grafo-Token", propiedades.token())
              .body(json.writeValueAsString(cuerpo))
              .retrieve()
              .body(String.class);
      T leido = lector.leer(json.readTree(respuesta));
      registrarExito();
      return Optional.of(leido);
    } catch (Exception e) {
      registrarFallo();
      // Sin pregunta, cuerpo, token ni mensaje de la excepción: solo el tipo de fallo.
      LOG.warn(
          "Asistente del negocio: el servicio falló en {} ({}), se usan reglas",
          ruta,
          e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  private ObjectNode foto(AreaNegocio area, FotoNegocio foto) {
    ObjectNode nodo = json.createObjectNode();
    ArrayNode filas = nodo.putArray("filas");
    switch (area) {
      case AGENDA -> {
        foto.agenda()
            .forEach(
                f ->
                    filas
                        .addObject()
                        .put("id", f.id())
                        .put("dia", f.dia())
                        .put("fecha", f.fecha().toString())
                        .put("hora", f.hora().toString())
                        .put("servicio", f.servicio())
                        .put("estado", f.estado())
                        .put("sucursal", f.sucursal()));
        nodo.put("total", foto.totalAgenda());
      }
      case INVENTARIO -> {
        foto.inventario()
            .forEach(
                f ->
                    filas
                        .addObject()
                        .put("id", f.id())
                        .put("insumo", f.insumo())
                        .put("cantidad", f.cantidad())
                        .put("minimo", f.minimo())
                        .put("unidad", f.unidad())
                        .put("bajo_minimo", f.bajoMinimo()));
        nodo.put("total", foto.totalInventario());
      }
      case COBROS -> {
        foto.cobros()
            .forEach(
                f ->
                    filas
                        .addObject()
                        .put("id", f.id())
                        .put("fecha", f.fecha().toString())
                        .put("servicio", f.servicio())
                        .put("total", f.total()));
        nodo.put("total", foto.totalCobros());
      }
    }
    return nodo;
  }

  private RutaNegocio leerRuta(JsonNode respuesta) {
    if (!respuesta.isObject() || !respuesta.path("areas").isArray()) {
      throw new IllegalArgumentException("se esperaba un objeto con areas");
    }
    return new RutaNegocio(
        areas(respuesta.path("areas")),
        respuesta.path("fuera_de_alcance").asBoolean(false),
        uso(respuesta));
  }

  private Respuestas leerRespuestas(JsonNode respuesta) {
    if (!respuesta.isObject() || !respuesta.path("respuestas").isArray()) {
      throw new IllegalArgumentException("se esperaba un objeto con respuestas");
    }
    List<RespuestaArea> respuestas = new ArrayList<>();
    for (JsonNode nodo : respuesta.path("respuestas")) {
      Optional<AreaNegocio> area = AreaNegocio.deClave(nodo.path("area").asText(""));
      if (area.isEmpty()) {
        continue;
      }
      if (!nodo.path("texto").isTextual() || !nodo.path("citas").isArray()) {
        throw new IllegalArgumentException("respuesta de área mal formada");
      }
      List<String> citas = new ArrayList<>();
      nodo.path("citas").forEach(c -> citas.add(c.asText()));
      respuestas.add(new RespuestaArea(area.get(), nodo.path("texto").asText(), citas));
    }
    return new Respuestas(respuestas, uso(respuesta));
  }

  private static List<AreaNegocio> areas(JsonNode nodo) {
    List<AreaNegocio> areas = new ArrayList<>();
    nodo.forEach(a -> AreaNegocio.deClave(a.asText("")).ifPresent(areas::add));
    return areas;
  }

  // Los tokens son informativos: si faltan cuentan como cero, no como falla del servicio.
  private static UsoNegocio uso(JsonNode respuesta) {
    JsonNode uso = respuesta.path("uso");
    return new UsoNegocio(
        uso.path("entrada").asInt(0), uso.path("salida").asInt(0), uso.path("llamadas").asInt(0));
  }

  @FunctionalInterface
  private interface Lector<T> {
    T leer(JsonNode respuesta);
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
