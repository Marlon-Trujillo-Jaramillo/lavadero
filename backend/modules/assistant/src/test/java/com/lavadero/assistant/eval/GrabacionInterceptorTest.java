package com.lavadero.assistant.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpResponse;

class GrabacionInterceptorTest {

  @TempDir Path directorio;

  private final HttpRequest peticion = mock(HttpRequest.class);

  @Test
  void grabarGuardaPorHuellaYDejaLeerLaRespuesta() throws Exception {
    byte[] cuerpoPeticion = "{\"modelo\":\"x\"}".getBytes(StandardCharsets.UTF_8);
    byte[] cuerpoRespuesta = "{\"choices\":[]}".getBytes(StandardCharsets.UTF_8);
    MockClientHttpResponse origen = new MockClientHttpResponse(cuerpoRespuesta, HttpStatus.OK);
    origen.getHeaders().setContentType(MediaType.APPLICATION_JSON);
    GrabacionInterceptor interceptor =
        new GrabacionInterceptor(ModoEval.GRABAR, directorio, millis -> {});

    ClientHttpResponse respuesta =
        interceptor.intercept(peticion, cuerpoPeticion, (request, body) -> origen);

    Path grabacion = directorio.resolve(GrabacionInterceptor.sha256(cuerpoPeticion) + ".json");
    assertThat(Files.readAllBytes(grabacion)).isEqualTo(cuerpoRespuesta);
    assertThat(respuesta.getBody().readAllBytes()).isEqualTo(cuerpoRespuesta);
    assertThat(respuesta.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
  }

  @Test
  void reproducirDevuelveLaGrabacionSinEjecutarLaRed() throws Exception {
    byte[] cuerpoPeticion = "petición".getBytes(StandardCharsets.UTF_8);
    byte[] grabado = "{\"usage\":{\"prompt_tokens\":3}}".getBytes(StandardCharsets.UTF_8);
    Files.write(directorio.resolve(GrabacionInterceptor.sha256(cuerpoPeticion) + ".json"), grabado);
    GrabacionInterceptor interceptor =
        new GrabacionInterceptor(ModoEval.REPRODUCIR, directorio, millis -> {});
    var ejecucion = mock(org.springframework.http.client.ClientHttpRequestExecution.class);

    ClientHttpResponse respuesta = interceptor.intercept(peticion, cuerpoPeticion, ejecucion);

    assertThat(respuesta.getBody().readAllBytes()).isEqualTo(grabado);
    assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
    verifyNoInteractions(ejecucion);
  }

  @Test
  void reproducirSinArchivoExplicaComoRegrabar() {
    GrabacionInterceptor interceptor =
        new GrabacionInterceptor(ModoEval.REPRODUCIR, directorio, millis -> {});

    assertThatThrownBy(() -> interceptor.intercept(peticion, new byte[0], null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Falta grabación: regraba con scripts/eval-asistente.sh --grabar");
    assertThatThrownBy(interceptor::verificar)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Falta grabación: regraba con scripts/eval-asistente.sh --grabar");
  }

  @Test
  void reintentaUn429YRegistraLaEsperaParaDescontarla() throws Exception {
    List<Long> esperas = new ArrayList<>();
    AtomicInteger intentos = new AtomicInteger();
    GrabacionInterceptor interceptor =
        new GrabacionInterceptor(ModoEval.VIVO, directorio, esperas::add);

    ClientHttpResponse respuesta =
        interceptor.intercept(
            peticion,
            new byte[0],
            (request, body) -> {
              if (intentos.incrementAndGet() == 1) {
                MockClientHttpResponse cuota =
                    new MockClientHttpResponse(new byte[0], HttpStatus.TOO_MANY_REQUESTS);
                cuota.getHeaders().set(HttpHeaders.RETRY_AFTER, "2");
                return cuota;
              }
              return new MockClientHttpResponse(
                  "{}".getBytes(StandardCharsets.UTF_8), HttpStatus.OK);
            });

    assertThat(intentos).hasValue(2);
    assertThat(esperas).containsExactly(2_000L);
    assertThat(interceptor.esperasMs()).isEqualTo(2_000L);
    assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
  }
}
