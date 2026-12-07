package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class VectorizadorHttpTest {

  private MockRestServiceServer servidor;
  private VectorizadorHttp vectorizador;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://grafo.test");
    servidor = MockRestServiceServer.bindTo(builder).build();
    vectorizador =
        new VectorizadorHttp(
            new GrafoAsistenteProperties("https://grafo.test", "secreto", 6),
            new ObjectMapper(),
            builder.build(),
            Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void parteEnLotesDe64YRecortaTextosLargos() {
    servidor
        .expect(requestTo("https://grafo.test/embeddings"))
        .andExpect(header("X-Grafo-Token", "secreto"))
        .andExpect(jsonPath("$.textos.length()").value(64))
        .andExpect(jsonPath("$.textos[0]").value("x".repeat(VectorizadorHttp.CARACTERES_MAX)))
        .andRespond(withSuccess(respuesta(64), MediaType.APPLICATION_JSON));
    servidor
        .expect(requestTo("https://grafo.test/embeddings"))
        .andExpect(jsonPath("$.textos.length()").value(6))
        .andRespond(withSuccess(respuesta(6), MediaType.APPLICATION_JSON));
    List<String> textos =
        IntStream.range(0, 70).mapToObj(i -> i == 0 ? "x".repeat(5000) : "texto " + i).toList();

    assertThat(vectorizador.vectorizar(textos)).hasValueSatisfying(v -> assertThat(v).hasSize(70));
    servidor.verify();
  }

  @Test
  void un4xxNoAbreElCircuito() {
    servidor
        .expect(ExpectedCount.times(4), requestTo("https://grafo.test/embeddings"))
        .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY));

    for (int i = 0; i < 4; i++) {
      assertThat(vectorizador.vectorizar(List.of("hola"))).isEmpty();
    }
    servidor.verify();
  }

  @Test
  void tresFallosDelServidorAbrenElCircuito() {
    servidor
        .expect(ExpectedCount.times(3), requestTo("https://grafo.test/embeddings"))
        .andRespond(withServerError());

    for (int i = 0; i < 5; i++) {
      assertThat(vectorizador.vectorizar(List.of("hola"))).isEmpty();
    }
    servidor.verify();
  }

  @Test
  void unaDimensionDistintaSeRechaza() {
    servidor
        .expect(requestTo("https://grafo.test/embeddings"))
        .andRespond(withSuccess("{\"vectores\":[[0.1,0.2]]}", MediaType.APPLICATION_JSON));

    assertThat(vectorizador.vectorizar(List.of("hola"))).isEmpty();
  }

  private static String respuesta(int cantidad) {
    String vector = "[" + String.join(",", Collections.nCopies(384, "0.05")) + "]";
    return "{\"modelo\":\"m\",\"dimension\":384,\"vectores\":["
        + String.join(",", Collections.nCopies(cantidad, vector))
        + "]}";
  }
}
