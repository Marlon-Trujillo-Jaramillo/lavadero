package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.assistant.application.port.AgentesNegocio.Respuestas;
import com.lavadero.assistant.application.port.RespuestaArea;
import com.lavadero.assistant.application.port.RutaNegocio;
import com.lavadero.assistant.application.port.UsoNegocio;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaCobro;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AgentesNegocioHttpTest {

  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 10, 0);

  private MockRestServiceServer servidor;
  private RestClient http;
  private RelojManual reloj;
  private AgentesNegocioHttp agentes;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://grafo.test");
    servidor = MockRestServiceServer.bindTo(builder).build();
    http = builder.build();
    reloj = new RelojManual(Instant.parse("2026-12-10T15:00:00Z"));
    agentes = nuevo(new GrafoAsistenteProperties("https://grafo.test", "secreto", 6));
  }

  @AfterEach
  void verificar() {
    servidor.verify();
  }

  @Test
  void enviaLaPreguntaYElMotorYLeeLaRuta() {
    servidor
        .expect(requestTo("https://grafo.test/negocio/ruta"))
        .andExpect(header("X-Grafo-Token", "secreto"))
        .andExpect(content().json("{\"pregunta\":\"¿qué compro?\",\"motor\":\"agents_sdk\"}", true))
        .andRespond(
            withSuccess(
                """
                {"areas":["inventario","marte","agenda"],"fuera_de_alcance":false,
                 "uso":{"entrada":10,"salida":2,"llamadas":1}}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(agentes.ruta("¿qué compro?"))
        .contains(
            new RutaNegocio(
                List.of(AreaNegocio.INVENTARIO, AreaNegocio.AGENDA),
                false,
                new UsoNegocio(10, 2, 1)));
  }

  @Test
  void mandaSoloLasAreasPedidasEnSnakeCaseYLeeLasRespuestas() {
    servidor
        .expect(requestTo("https://grafo.test/negocio/responder"))
        .andExpect(header("X-Grafo-Token", "secreto"))
        .andExpect(
            content()
                .json(
                    """
                    {"pregunta":"¿qué compro?","ahora":"2026-12-10T10:00","motor":"agents_sdk",
                     "fotos":{
                       "inventario":{"filas":[
                         {"id":"i1","insumo":"Talco","cantidad":1.5,"minimo":2,"unidad":"kg",
                          "bajo_minimo":true}],"total":1},
                       "cobros":{"filas":[
                         {"id":"c1","fecha":"2026-12-08","servicio":"Fade","total":25000}],
                        "total":3}}}
                    """,
                    true))
        .andRespond(
            withSuccess(
                """
                {"respuestas":[
                  {"area":"inventario","texto":"Compra talco","citas":["i1"]},
                  {"area":"otra","texto":"x","citas":[]}],
                 "uso":{"entrada":30,"salida":8,"llamadas":2}}
                """,
                MediaType.APPLICATION_JSON));

    Optional<Respuestas> r =
        agentes.responder(
            "¿qué compro?", foto(), Set.of(AreaNegocio.INVENTARIO, AreaNegocio.COBROS), AHORA);

    assertThat(r)
        .contains(
            new Respuestas(
                List.of(new RespuestaArea(AreaNegocio.INVENTARIO, "Compra talco", List.of("i1"))),
                new UsoNegocio(30, 8, 2)));
  }

  @Test
  void agendaSeEnviaConSusClaves() {
    servidor
        .expect(requestTo("https://grafo.test/negocio/responder"))
        .andExpect(
            content()
                .json(
                    """
                    {"fotos":{"agenda":{"filas":[
                      {"id":"a1","dia":"hoy","fecha":"2026-12-10","hora":"16:00","servicio":"Fade",
                       "estado":"CONFIRMADA","sucursal":"Principal"}],"total":1}}}
                    """,
                    false))
        .andRespond(withSuccess("{\"respuestas\":[]}", MediaType.APPLICATION_JSON));

    assertThat(agentes.responder("agenda", foto(), Set.of(AreaNegocio.AGENDA), AHORA))
        .contains(new Respuestas(List.of(), UsoNegocio.cero()));
  }

  @Test
  void unaRespuesta503SeConvierteEnVacio() {
    servidor
        .expect(requestTo("https://grafo.test/negocio/ruta"))
        .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

    assertThat(agentes.ruta("hola")).isEmpty();
  }

  @Test
  void unJsonRaroSeConvierteEnVacio() {
    servidor
        .expect(requestTo("https://grafo.test/negocio/ruta"))
        .andRespond(withSuccess("{\"areas\":\"agenda\"}", MediaType.APPLICATION_JSON));

    assertThat(agentes.ruta("hola")).isEmpty();
  }

  @Test
  void sinConfigurarNoLlamaAlServicio() {
    agentes = nuevo(new GrafoAsistenteProperties("", "", 0));

    assertThat(agentes.ruta("hola")).isEmpty();
  }

  @Test
  void trasTresFallosAbreElCircuitoYSeCierraALosSesentaSegundos() {
    servidor
        .expect(times(3), requestTo("https://grafo.test/negocio/ruta"))
        .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
    for (int i = 0; i < 3; i++) {
      assertThat(agentes.ruta("hola")).isEmpty();
    }

    // Circuito abierto: no llega ninguna petición más (el servidor las rechazaría).
    assertThat(agentes.ruta("hola")).isEmpty();

    reloj.avanzar(Duration.ofSeconds(61));
    servidor.reset();
    servidor
        .expect(requestTo("https://grafo.test/negocio/ruta"))
        .andRespond(
            withSuccess(
                "{\"areas\":[\"agenda\"],\"fuera_de_alcance\":false}", MediaType.APPLICATION_JSON));
    assertThat(agentes.ruta("hola")).isPresent();
  }

  private AgentesNegocioHttp nuevo(GrafoAsistenteProperties propiedades) {
    return new AgentesNegocioHttp(propiedades, new ObjectMapper(), http, reloj, "agents_sdk");
  }

  private static FotoNegocio foto() {
    return new FotoNegocio(
        List.of(
            new FilaAgenda(
                "a1",
                "hoy",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(16, 0),
                "Fade",
                "CONFIRMADA",
                "Principal")),
        1,
        List.of(
            new FilaInventario(
                "i1", "Talco", new BigDecimal("1.5"), new BigDecimal("2"), "kg", true)),
        1,
        List.of(new FilaCobro("c1", LocalDate.of(2026, 12, 8), "Fade", new BigDecimal("25000"))),
        3,
        new BigDecimal("75000"));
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
