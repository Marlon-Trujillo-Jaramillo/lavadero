package com.lavadero.invoicing.infrastructure.emisor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.application.port.ResultadoEmision.Resultado;
import com.lavadero.invoicing.application.port.SolicitudEmision;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class EmisorMatiasTest {

  private static final SolicitudEmision SOLICITUD =
      new SolicitudEmision(
          "900123456-7",
          "Lavadero S.A.S.",
          "18760000001",
          "SETT",
          7,
          Instant.parse("2026-12-01T15:00:00Z"),
          "Servicio de lavado: Lavado básico",
          TotalesFactura.desdePrecioConIva(
              Money.cop(new BigDecimal("25000")), new BigDecimal("19")),
          null);

  private MockRestServiceServer servidor;
  private EmisorMatias emisor;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("https://matias.test/api/ubl2.1");
    servidor = MockRestServiceServer.bindTo(builder).build();
    emisor = new EmisorMatias(new ObjectMapper(), builder.build());
  }

  @Test
  void enviaLaFacturaDeVentaConNumeracionTotalesEIvaYLeeElCufe() {
    servidor
        .expect(requestTo("https://matias.test/api/ubl2.1/invoice"))
        .andExpect(jsonPath("$.type_document_id").value(1))
        .andExpect(jsonPath("$.prefix").value("SETT"))
        .andExpect(jsonPath("$.document_number").value("7"))
        .andExpect(jsonPath("$.date").value("2026-12-01"))
        .andExpect(jsonPath("$.customer.dni").value(EmisorMatias.CONSUMIDOR_FINAL_DNI))
        .andExpect(jsonPath("$.legal_monetary_totals.payable_amount").value("25000.00"))
        .andExpect(jsonPath("$.legal_monetary_totals.line_extension_amount").value("21008.40"))
        .andExpect(jsonPath("$.tax_totals[0].tax_amount").value("3991.60"))
        .andExpect(jsonPath("$.tax_totals[0].percent").value("19.00"))
        .andRespond(
            withSuccess(
                """
                {"uuid":"u1","XmlDocumentKey":"cufe-384","success":true,
                 "response":{"IsValid":"true","StatusCode":"00","StatusDescription":"Procesado Correctamente."},
                 "pdf":{"url":"https://matias.test/f.pdf"}}
                """,
                MediaType.APPLICATION_JSON));

    ResultadoEmision r = emisor.emitir(SOLICITUD);

    assertThat(r.resultado()).isEqualTo(Resultado.ACEPTADA);
    assertThat(r.cufe()).isEqualTo("cufe-384");
    assertThat(r.pdfUrl()).isEqualTo("https://matias.test/f.pdf");
    servidor.verify();
  }

  @Test
  void aNombreDelClienteEnviaSuDocumentoSinDigitoDeVerificacion() {
    SolicitudEmision conNit =
        new SolicitudEmision(
            SOLICITUD.nitEmisor(),
            SOLICITUD.razonSocialEmisor(),
            SOLICITUD.resolucion(),
            SOLICITUD.prefijo(),
            SOLICITUD.numero(),
            SOLICITUD.fecha(),
            SOLICITUD.descripcionServicio(),
            SOLICITUD.totales(),
            new com.lavadero.invoicing.domain.model.Adquirente(
                com.lavadero.invoicing.domain.model.Adquirente.TipoDocumento.NIT,
                "900123456-7",
                "Transportes SAS",
                "pagos@transportes.co"));
    servidor
        .expect(requestTo("https://matias.test/api/ubl2.1/invoice"))
        .andExpect(jsonPath("$.customer.dni").value("900123456"))
        .andExpect(jsonPath("$.customer.company_name").value("Transportes SAS"))
        .andExpect(jsonPath("$.customer.identity_document_id").value("31"))
        .andExpect(jsonPath("$.customer.email").value("pagos@transportes.co"))
        .andRespond(
            withSuccess(
                "{\"XmlDocumentKey\":\"c\",\"response\":{\"StatusCode\":\"00\"}}",
                MediaType.APPLICATION_JSON));

    assertThat(emisor.emitir(conNit).resultado()).isEqualTo(Resultado.ACEPTADA);
  }

  @Test
  void unRechazoDeLaDianLlegaConHttp200YSuMotivo() {
    servidor
        .expect(requestTo("https://matias.test/api/ubl2.1/invoice"))
        .andRespond(
            withSuccess(
                """
                {"success":true,"response":{"IsValid":"false","StatusCode":"99",
                 "StatusDescription":"Validación Fallida",
                 "ErrorMessage":{"string":["Regla: FAD06, Rechazo: esquema"]}}}
                """,
                MediaType.APPLICATION_JSON));

    ResultadoEmision r = emisor.emitir(SOLICITUD);

    assertThat(r.resultado()).isEqualTo(Resultado.RECHAZADA);
    assertThat(r.motivo()).contains("FAD06");
  }

  @Test
  void siNoSeSabeSiLlegoQuedaEnProcesoParaReintentarConElMismoNumero() {
    servidor
        .expect(requestTo("https://matias.test/api/ubl2.1/invoice"))
        .andRespond(
            withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"DOCUMENT_POSSIBLY_SENT\"}"));

    assertThat(emisor.emitir(SOLICITUD).resultado()).isEqualTo(Resultado.EN_PROCESO);
  }

  @Test
  void credencialesInvalidasEsUnErrorDeEnvio() {
    servidor
        .expect(requestTo("https://matias.test/api/ubl2.1/invoice"))
        .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

    assertThat(emisor.emitir(SOLICITUD).resultado()).isEqualTo(Resultado.ERROR);
  }
}
