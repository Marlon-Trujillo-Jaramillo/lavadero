package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.port.DecisionGrafo;
import com.lavadero.assistant.application.port.DecisionGrafo.Tipo;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.RespuestaIntencion.Uso;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GrafoAsistenteHttpTest {

  private static final List<TurnoModelo> CONVERSACION =
      List.of(
          new TurnoModelo.Sistema("instrucciones exactas"),
          new TurnoModelo.Usuario("quiero un lavado"),
          new TurnoModelo.Asistente("¿Para qué día?"),
          new TurnoModelo.Usuario("mañana a las 3"));
  private static final List<String> SERVICIOS = List.of("Lavado básico", "Lavado premium");
  private static final List<LocalDateTime> RESERVAS =
      List.of(LocalDateTime.of(2026, 12, 10, 9, 0), LocalDateTime.of(2026, 12, 12, 16, 30));
  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 9, 10, 0);
  private static final Uso USO = new Uso(12, 7);

  private MockRestServiceServer servidor;
  private RestClient http;
  private RelojManual reloj;
  private GrafoAsistenteHttp grafo;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://grafo.test");
    servidor = MockRestServiceServer.bindTo(builder).build();
    http = builder.build();
    reloj = new RelojManual(Instant.parse("2026-12-09T15:00:00Z"));
    grafo =
        new GrafoAsistenteHttp(
            propiedades("https://grafo.test", "secreto", 6), json(), http, reloj);
  }

  @AfterEach
  void verificarPeticiones() {
    servidor.verify();
  }

  @Test
  void enviaElTurnoCompletoConElTokenYLeeLaIntencionYSuUso() {
    servidor
        .expect(requestTo("https://grafo.test/turno"))
        .andExpect(header("X-Grafo-Token", "secreto"))
        .andExpect(
            content()
                .json(
                    """
                    {
                      "thread_id":"hilo-firmado",
                      "mensajes":[
                        {"role":"system","content":"instrucciones exactas"},
                        {"role":"user","content":"quiero un lavado"},
                        {"role":"assistant","content":"¿Para qué día?"},
                        {"role":"user","content":"mañana a las 3"}
                      ],
                      "servicios":["Lavado básico","Lavado premium"],
                      "reservas":["2026-12-10T09:00","2026-12-12T16:30"],
                      "ahora":"2026-12-09T10:00"
                    }
                    """,
                    true))
        .andRespond(
            withSuccess(
                """
                {"tipo":"intencion","intencion":{"accion":"reservar","servicio":"Lavado básico",
                "fecha":"2026-12-10","hora":"15:00","numero_reserva":null},
                "uso":{"entrada":12,"salida":7}}
                """,
                MediaType.APPLICATION_JSON));

    Optional<DecisionGrafo> decision = decidir();

    assertThat(decision)
        .contains(
            new DecisionGrafo(
                Tipo.INTENCION,
                new Intencion(
                    Accion.RESERVAR,
                    "Lavado básico",
                    LocalDate.of(2026, 12, 10),
                    LocalTime.of(15, 0),
                    null),
                null,
                null,
                USO));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "servicios",
        "horarios",
        "reservar",
        "mis_reservas",
        "cancelar",
        "aclarar",
        "otra"
      })
  void leeLasAccionesDeLaIntencionEnMinusculas(String accion) {
    servidor
        .expect(requestTo("https://grafo.test/turno"))
        .andRespond(
            withSuccess(
                """
                {"tipo":"intencion","intencion":{"accion":"%s","servicio":null,"fecha":null,
                "hora":null,"numero_reserva":null},"uso":{"entrada":12,"salida":7}}
                """
                    .formatted(accion),
                MediaType.APPLICATION_JSON));

    DecisionGrafo decision = decidir().orElseThrow();

    assertThat(decision.intencion().accion())
        .isEqualTo(Accion.valueOf(accion.toUpperCase(Locale.ROOT)));
  }

  @Test
  void leeLaSolicitudDeConfirmacionDeCancelacion() {
    responde(
        """
        {"tipo":"confirmar_cancelacion","numeroReserva":2,"inicio":"2026-12-12T16:30",
        "uso":{"entrada":12,"salida":7}}
        """);

    assertThat(decidir())
        .contains(new DecisionGrafo(Tipo.CONFIRMAR_CANCELACION, null, 2, RESERVAS.get(1), USO));
  }

  @Test
  void sinUsoCuentaCeroTokensYNoEsFalla() {
    responde(
        """
        {"tipo":"sin_intencion"}
        """);

    assertThat(decidir())
        .contains(
            new DecisionGrafo(
                Tipo.SIN_INTENCION, null, null, null, new RespuestaIntencion.Uso(0, 0)));
  }

  @Test
  void unaConfirmacionSinInicioNoSirve() {
    responde(
        """
        {"tipo":"confirmar_cancelacion","numeroReserva":2,
        "uso":{"entrada":12,"salida":7}}
        """);

    assertThat(decidir()).isEmpty();
  }

  @Test
  void leeLaCancelacionConfirmada() {
    responde(
        """
        {"tipo":"cancelacion_confirmada","numeroReserva":2,"inicio":"2026-12-12T16:30",
        "uso":{"entrada":12,"salida":7}}
        """);

    assertThat(decidir())
        .contains(new DecisionGrafo(Tipo.CANCELACION_CONFIRMADA, null, 2, RESERVAS.get(1), USO));
  }

  @Test
  void leeLaCancelacionDescartada() {
    responde(
        """
        {"tipo":"cancelacion_descartada","uso":{"entrada":12,"salida":7}}
        """);

    assertThat(decidir())
        .contains(new DecisionGrafo(Tipo.CANCELACION_DESCARTADA, null, null, null, USO));
  }

  @Test
  void leeSinIntencion() {
    responde(
        """
        {"tipo":"sin_intencion","uso":{"entrada":12,"salida":7}}
        """);

    assertThat(decidir()).contains(new DecisionGrafo(Tipo.SIN_INTENCION, null, null, null, USO));
  }

  @Test
  void un401DevuelveVacio() {
    responde(withStatus(HttpStatus.UNAUTHORIZED));

    assertThat(decidir()).isEmpty();
  }

  @Test
  void unFalloDeRedDevuelveVacio() {
    servidor
        .expect(requestTo("https://grafo.test/turno"))
        .andRespond(
            request -> {
              throw new SocketTimeoutException("tiempo agotado");
            });

    assertThat(decidir()).isEmpty();
  }

  @Test
  void unJsonMalFormadoDevuelveVacio() {
    responde("{roto");

    assertThat(decidir()).isEmpty();
  }

  @Test
  void unJsonInesperadoDevuelveVacio() {
    responde("{\"tipo\":\"intencion\",\"uso\":{\"entrada\":12,\"salida\":7}}");

    assertThat(decidir()).isEmpty();
  }

  @Test
  void sinConfiguracionNoHacePeticionesYElTimeoutPorDefectoEsSeisSegundos() {
    GrafoAsistenteProperties propiedades = propiedades("", "", 0);
    grafo = new GrafoAsistenteHttp(propiedades, json(), http, reloj);

    assertThat(decidir()).isEmpty();
    assertThat(propiedades.configurado()).isFalse();
    assertThat(propiedades.timeoutSegundos()).isEqualTo(6);
  }

  @Test
  void trasTresFallosAbreElCircuitoPorSesentaSegundos() {
    servidor
        .expect(times(3), requestTo("https://grafo.test/turno"))
        .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
    respondeSinIntencion();
    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isEmpty();

    assertThat(decidir()).isEmpty();
    reloj.avanzar(Duration.ofSeconds(59));
    assertThat(decidir()).isEmpty();

    reloj.avanzar(Duration.ofSeconds(1));
    assertThat(decidir()).contains(new DecisionGrafo(Tipo.SIN_INTENCION, null, null, null, USO));
  }

  @Test
  void unaRespuestaValidaReiniciaLaCuentaDeFallos() {
    servidor
        .expect(times(2), requestTo("https://grafo.test/turno"))
        .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
    respondeSinIntencion();
    servidor
        .expect(times(2), requestTo("https://grafo.test/turno"))
        .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
    respondeSinIntencion();

    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isPresent();
    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isEmpty();
    assertThat(decidir()).isPresent();
  }

  private Optional<DecisionGrafo> decidir() {
    return grafo.decidir("hilo-firmado", CONVERSACION, SERVICIOS, () -> RESERVAS, AHORA);
  }

  private void respondeSinIntencion() {
    responde(
        """
        {"tipo":"sin_intencion","uso":{"entrada":12,"salida":7}}
        """);
  }

  private void responde(String cuerpo) {
    responde(withSuccess(cuerpo, MediaType.APPLICATION_JSON));
  }

  private void responde(org.springframework.test.web.client.ResponseCreator respuesta) {
    servidor.expect(requestTo("https://grafo.test/turno")).andRespond(respuesta);
  }

  private static ObjectMapper json() {
    return new ObjectMapper();
  }

  private static GrafoAsistenteProperties propiedades(String url, String token, int timeout) {
    return new GrafoAsistenteProperties(url, token, timeout);
  }

  private static final class RelojManual extends Clock {
    private Instant ahora;

    private RelojManual(Instant ahora) {
      this.ahora = ahora;
    }

    private void avanzar(Duration duracion) {
      ahora = ahora.plus(duracion);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return ahora;
    }
  }
}
