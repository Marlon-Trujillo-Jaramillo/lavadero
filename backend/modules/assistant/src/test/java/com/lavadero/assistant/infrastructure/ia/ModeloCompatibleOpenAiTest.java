package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.port.Herramienta;
import com.lavadero.assistant.application.port.PasoModelo;
import com.lavadero.assistant.application.port.TurnoModelo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ModeloCompatibleOpenAiTest {

  private static final List<Herramienta> HERRAMIENTAS =
      List.of(
          new Herramienta(
              "horarios_libres",
              "Horarios libres",
              Map.of("fecha", "AAAA-MM-DD"),
              List.of("fecha")));
  private static final List<TurnoModelo> CONVERSACION =
      List.of(new TurnoModelo.Sistema("reglas"), new TurnoModelo.Usuario("hola"));

  @Test
  void sinLlaveNoLlamaANadieYDevuelveVacio() {
    var modelo =
        new ModeloCompatibleOpenAi(propiedades(""), new ObjectMapper(), RestClient.create());

    assertThat(modelo.siguientePaso(CONVERSACION, HERRAMIENTAS)).isEmpty();
  }

  @Test
  void enviaElFormatoDeOpenAiYLeeLasLlamadasAHerramientas() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://ia.test/v1");
    MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    servidor
        .expect(requestTo("https://ia.test/v1/chat/completions"))
        .andExpect(header("Authorization", "Bearer llave"))
        .andExpect(jsonPath("$.model").value("modelo-x"))
        .andExpect(jsonPath("$.messages[0].role").value("system"))
        .andExpect(jsonPath("$.tools[0].function.name").value("horarios_libres"))
        .andExpect(jsonPath("$.tools[0].function.parameters.required[0]").value("fecha"))
        .andRespond(
            withSuccess(
                """
                {"choices":[{"message":{"role":"assistant","content":null,
                  "tool_calls":[{"id":"call_1","type":"function","function":{
                    "name":"horarios_libres","arguments":"{\\"fecha\\":\\"2026-12-02\\"}"}}]}}],
                  "usage":{"prompt_tokens":123,"completion_tokens":45}}
                """,
                MediaType.APPLICATION_JSON));
    var modelo =
        new ModeloCompatibleOpenAi(propiedades("llave"), new ObjectMapper(), builder.build());

    Optional<PasoModelo> paso = modelo.siguientePaso(CONVERSACION, HERRAMIENTAS);

    assertThat(paso).isPresent();
    assertThat(paso.get().llamadas()).hasSize(1);
    assertThat(paso.get().llamadas().getFirst().argumento("fecha")).isEqualTo("2026-12-02");
    assertThat(paso.get().uso()).isEqualTo(new PasoModelo.Uso(123, 45));
    servidor.verify();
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

    assertThat(modelo.siguientePaso(CONVERSACION, HERRAMIENTAS)).isEmpty();
  }

  private static AsistenteIaProperties propiedades(String llave) {
    return new AsistenteIaProperties("https://ia.test/v1", llave, "modelo-x", 5, 20, 5);
  }
}
