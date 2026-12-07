package com.lavadero.assistant.infrastructure.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.port.Vectorizador;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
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
 * {@code POST /embeddings} del servicio Python (mismo URL y token que el grafo, spec 029).
 * Cualquier fallo devuelve vacío y la búsqueda sigue por texto. Tras 3 fallos seguidos no se llama
 * durante 60 s, para no sumar el tiempo de espera a cada pregunta mientras el servicio está
 * dormido.
 */
@Component
@EnableConfigurationProperties(GrafoAsistenteProperties.class)
public class VectorizadorHttp implements Vectorizador {

  private static final Logger LOG = LoggerFactory.getLogger(VectorizadorHttp.class);
  static final int DIMENSION = 384;
  private static final int FALLOS_PARA_ABRIR = 3;
  private static final Duration CIRCUITO_ABIERTO = Duration.ofSeconds(60);

  private final GrafoAsistenteProperties propiedades;
  private final ObjectMapper json;
  private final RestClient http;
  private final Clock reloj;
  private int fallosSeguidos;
  private Instant abiertoHasta = Instant.MIN;

  @Autowired
  public VectorizadorHttp(GrafoAsistenteProperties propiedades, ObjectMapper json, Clock reloj) {
    this(propiedades, json, clienteHttp(propiedades), reloj);
  }

  VectorizadorHttp(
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
  public synchronized Optional<List<float[]>> vectorizar(List<String> textos) {
    if (textos.isEmpty()) {
      return Optional.of(List.of());
    }
    if (!propiedades.configurado() || reloj.instant().isBefore(abiertoHasta)) {
      return Optional.empty();
    }
    try {
      String respuesta =
          http.post()
              .uri("/embeddings")
              .contentType(MediaType.APPLICATION_JSON)
              .header("X-Grafo-Token", propiedades.token())
              .body(json.writeValueAsString(Map.of("textos", textos)))
              .retrieve()
              .body(String.class);
      List<float[]> vectores = leer(json.readTree(respuesta), textos.size());
      fallosSeguidos = 0;
      return Optional.of(vectores);
    } catch (Exception e) {
      if (++fallosSeguidos >= FALLOS_PARA_ABRIR) {
        abiertoHasta = reloj.instant().plus(CIRCUITO_ABIERTO);
        fallosSeguidos = 0;
      }
      LOG.warn(
          "Asistente: embeddings no disponibles ({}), se busca solo por texto",
          e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  static List<float[]> leer(JsonNode cuerpo, int esperados) {
    JsonNode lista = cuerpo.path("vectores");
    if (!lista.isArray() || lista.size() != esperados) {
      throw new IllegalStateException("cantidad de vectores distinta a la pedida");
    }
    List<float[]> vectores = new ArrayList<>(esperados);
    for (JsonNode nodo : lista) {
      if (!nodo.isArray() || nodo.size() != DIMENSION) {
        throw new IllegalStateException("dimensión inesperada");
      }
      float[] v = new float[DIMENSION];
      for (int i = 0; i < DIMENSION; i++) {
        v[i] = (float) nodo.get(i).asDouble();
      }
      vectores.add(v);
    }
    return vectores;
  }
}
