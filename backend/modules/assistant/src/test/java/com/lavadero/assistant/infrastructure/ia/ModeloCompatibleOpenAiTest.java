package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ModeloCompatibleOpenAiTest {

  private static final List<String> SERVICIOS = List.of("Lavado básico", "Lavado premium");
  private static final List<TurnoModelo> CONVERSACION =
      List.of(new TurnoModelo.Sistema("reglas"), new TurnoModelo.Usuario("hola"));

  @Test
  void sinLlaveNoLlamaANadieYDevuelveVacio() {
    var modelo =
        new ModeloCompatibleOpenAi(propiedades(""), new ObjectMapper(), RestClient.create());

    assertThat(modelo.intencion(CONVERSACION, SERVICIOS)).isEmpty();
  }

  @Test
  void pideElJsonConEsquemaEstrictoYLeeLaIntencionYLosTokens() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://ia.test/v1");
    MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    servidor
        .expect(requestTo("https://ia.test/v1/chat/completions"))
        .andExpect(header("Authorization", "Bearer llave"))
        .andExpect(jsonPath("$.model").value("modelo-x"))
        .andExpect(jsonPath("$.messages[0].role").value("system"))
        .andExpect(jsonPath("$.tools").doesNotExist())
        .andExpect(jsonPath("$.response_format.type").value("json_schema"))
        .andExpect(jsonPath("$.response_format.json_schema.strict").value(true))
        .andExpect(
            jsonPath("$.response_format.json_schema.schema.additionalProperties").value(false))
        .andExpect(jsonPath("$.response_format.json_schema.schema.required.length()").value(5))
        .andExpect(
            jsonPath("$.response_format.json_schema.schema.properties.servicio.enum[0]")
                .value("Lavado básico"))
        .andExpect(
            jsonPath("$.response_format.json_schema.schema.properties.servicio.enum[2]")
                .value(nullValue()))
        .andExpect(
            jsonPath("$.response_format.json_schema.schema.properties.accion.enum.length()")
                .value(9))
        .andExpect(
            jsonPath("$.response_format.json_schema.schema.properties.accion.enum[7]")
                .value("consejo"))
        .andRespond(
            withSuccess(
                """
                {"choices":[{"message":{"role":"assistant","content":
                  "{\\"accion\\":\\"reservar\\",\\"servicio\\":\\"Lavado básico\\",\\"fecha\\":\\"2026-12-10\\",\\"hora\\":\\"15:00\\",\\"numero_reserva\\":null}"}}],
                  "usage":{"prompt_tokens":123,"completion_tokens":45}}
                """,
                MediaType.APPLICATION_JSON));
    var modelo =
        new ModeloCompatibleOpenAi(propiedades("llave"), new ObjectMapper(), builder.build());

    Optional<RespuestaIntencion> respuesta = modelo.intencion(CONVERSACION, SERVICIOS);

    assertThat(respuesta).isPresent();
    assertThat(respuesta.get().intencion())
        .isEqualTo(
            new Intencion(
                Accion.RESERVAR,
                "Lavado básico",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(15, 0),
                null));
    assertThat(respuesta.get().uso()).isEqualTo(new RespuestaIntencion.Uso(123, 45));
    servidor.verify();
  }

  @Test
  void unJsonIlegibleSeDevuelveConSuProblemaParaElReintento() {
    var modelo = modeloQueResponde("{\"accion\":\"volar\",\"fecha\":\"ayer\"}");

    RespuestaIntencion respuesta = modelo.intencion(CONVERSACION, SERVICIOS).orElseThrow();

    assertThat(respuesta.intencion()).isNull();
    assertThat(respuesta.problema()).contains("volar");
    assertThat(respuesta.texto()).contains("volar");
  }

  @Test
  void unaFechaMalFormadaEsIlegible() {
    var modelo = modeloQueResponde("{\"accion\":\"horarios\",\"fecha\":\"mañana\"}");

    assertThat(modelo.intencion(CONVERSACION, SERVICIOS).orElseThrow().problema())
        .contains("no se pudo leer");
  }

  @Test
  void unErrorDelProveedorDevuelveVacioParaUsarElRespaldo() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://ia.test/v1");
    MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    servidor
        .expect(requestTo("https://ia.test/v1/chat/completions"))
        .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
    var modelo =
        new ModeloCompatibleOpenAi(propiedades("llave"), new ObjectMapper(), builder.build());

    assertThat(modelo.intencion(CONVERSACION, SERVICIOS)).isEmpty();
  }

  private static ModeloCompatibleOpenAi modeloQueResponde(String contenido) {
    ObjectMapper json = new ObjectMapper();
    RestClient.Builder builder = RestClient.builder().baseUrl("https://ia.test/v1");
    MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    servidor
        .expect(requestTo("https://ia.test/v1/chat/completions"))
        .andRespond(
            withSuccess(
                json.createObjectNode()
                    .set(
                        "choices",
                        json.createArrayNode()
                            .add(
                                json.createObjectNode()
                                    .set(
                                        "message",
                                        json.createObjectNode().put("content", contenido))))
                    .toString(),
                MediaType.APPLICATION_JSON));
    return new ModeloCompatibleOpenAi(propiedades("llave"), json, builder.build());
  }

  private static AsistenteIaProperties propiedades(String llave) {
    return new AsistenteIaProperties("https://ia.test/v1", llave, "modelo-x", 5, 20, 5);
  }
}
