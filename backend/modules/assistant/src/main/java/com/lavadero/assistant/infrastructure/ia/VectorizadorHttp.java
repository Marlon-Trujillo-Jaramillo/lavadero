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
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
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

  /** Lo que acepta {@code /embeddings} por llamada (ver asistente_grafo/app/main.py). */
  static final int LOTE = 64;

  /** El modelo lee 128 tokens: más texto no cambia el vector y el servicio rechaza > 2.000. */
  static final int CARACTERES_MAX = 1500;

  private final AtomicInteger fallosSeguidos = new AtomicInteger();
  private volatile Instant abiertoHasta = Instant.MIN;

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

  /**
   * Sin {@code synchronized}: cada pregunta llama por su cuenta. El circuito es aproximado a
   * propósito (dos hilos pueden contar el mismo fallo); lo importante es no esperar en cola.
   */
  @Override
  public Optional<List<float[]>> vectorizar(List<String> textos) {
    if (textos.isEmpty()) {
      return Optional.of(List.of());
    }
    if (!propiedades.configurado() || reloj.instant().isBefore(abiertoHasta)) {
      return Optional.empty();
    }
    List<float[]> vectores = new ArrayList<>(textos.size());
    for (int i = 0; i < textos.size(); i += LOTE) {
      Optional<List<float[]>> lote = lote(textos.subList(i, Math.min(i + LOTE, textos.size())));
      if (lote.isEmpty()) {
        return Optional.empty();
      }
      vectores.addAll(lote.get());
    }
    return Optional.of(vectores);
  }

  private Optional<List<float[]>> lote(List<String> textos) {
    List<String> recortados =
        textos.stream()
            .map(t -> t.length() <= CARACTERES_MAX ? t : t.substring(0, CARACTERES_MAX))
            .toList();
    try {
      String respuesta =
          http.post()
              .uri("/embeddings")
              .contentType(MediaType.APPLICATION_JSON)
              .header("X-Grafo-Token", propiedades.token())
              .body(json.writeValueAsString(Map.of("textos", recortados)))
              .retrieve()
              .body(String.class);
      List<float[]> vectores = leer(json.readTree(respuesta), textos.size());
      fallosSeguidos.set(0);
      return Optional.of(vectores);
    } catch (HttpClientErrorException e) {
      // Un 4xx es un pedido mal formado de este lado, no una caída: no abre el circuito.
      LOG.warn("Asistente: el servicio de embeddings rechazó el pedido ({})", e.getStatusCode());
      return Optional.empty();
    } catch (Exception e) {
      if (fallosSeguidos.incrementAndGet() >= FALLOS_PARA_ABRIR) {
        abiertoHasta = reloj.instant().plus(CIRCUITO_ABIERTO);
        fallosSeguidos.set(0);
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
