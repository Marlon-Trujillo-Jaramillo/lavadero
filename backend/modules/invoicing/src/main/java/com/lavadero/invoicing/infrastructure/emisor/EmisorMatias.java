package com.lavadero.invoicing.infrastructure.emisor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lavadero.invoicing.application.port.EmisorFacturas;
import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.application.port.ResultadoEmision.Resultado;
import com.lavadero.invoicing.application.port.SolicitudEmision;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

/**
 * Factura de venta a consumidor final vía MATIAS API ({@code POST /invoice}, UBL 2.1). Solo se
 * activa con {@code lavadero.facturacion.proveedor=matias}; por defecto se usa {@link
 * EmisorSimulado}.
 *
 * <p>Cómo se lee la respuesta (docs.matias-api.com): HTTP 200 aun si la DIAN rechaza. Aceptada =
 * {@code response.StatusCode == "00"}; {@code "99"} = rechazada (motivo en {@code
 * ErrorMessage.string}); {@code "98"} = la DIAN sigue procesando. HTTP 409/503 y el 500 {@code
 * DOCUMENT_POSSIBLY_SENT} = no se sabe si llegó: EN_PROCESO, se reintenta con el MISMO número.
 *
 * <p>Pendiente de confirmar con MATIAS (ver docs/specs/018): el catálogo exacto para "consumidor
 * final" ({@code identity_document_id}, ciudad, régimen) y la unidad de medida de un servicio.
 */
@Component
@ConditionalOnProperty(prefix = "lavadero.facturacion", name = "proveedor", havingValue = "matias")
@EnableConfigurationProperties(MatiasProperties.class)
public class EmisorMatias implements EmisorFacturas {

  private static final Logger LOG = LoggerFactory.getLogger(EmisorMatias.class);
  private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
  static final String CONSUMIDOR_FINAL_DNI = "222222222222";

  private final ObjectMapper json;
  private final RestClient http;

  @Autowired
  public EmisorMatias(MatiasProperties propiedades, ObjectMapper json) {
    this(json, clienteHttp(propiedades));
  }

  EmisorMatias(ObjectMapper json, RestClient http) {
    this.json = json;
    this.http = http;
  }

  private static RestClient clienteHttp(MatiasProperties p) {
    SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
    fabrica.setConnectTimeout(Duration.ofSeconds(10));
    fabrica.setReadTimeout(Duration.ofSeconds(p.timeoutSegundos()));
    return RestClient.builder()
        .baseUrl(p.baseUrl())
        .defaultHeader("Authorization", "Bearer " + (p.token() == null ? "" : p.token()))
        .defaultHeader("Accept", "application/json")
        .requestFactory(fabrica)
        .build();
  }

  @Override
  public String nombre() {
    return "matias";
  }

  @Override
  public ResultadoEmision emitir(SolicitudEmision solicitud) {
    try {
      String cuerpo =
          http.post()
              .uri("/invoice")
              .contentType(MediaType.APPLICATION_JSON)
              .body(json.writeValueAsString(cuerpo(solicitud)))
              .retrieve()
              .body(String.class);
      return leer(json.readTree(cuerpo));
    } catch (HttpStatusCodeException e) {
      return porCodigoHttp(e);
    } catch (Exception e) {
      LOG.warn("Facturación: no se pudo contactar a MATIAS ({})", e.getClass().getSimpleName());
      return ResultadoEmision.con(
          Resultado.ERROR, "No se pudo contactar al proveedor de facturación");
    }
  }

  ObjectNode cuerpo(SolicitudEmision s) {
    TotalesFactura t = s.totales();
    String subtotal = dinero(t.subtotal().monto());
    String iva = dinero(t.iva().monto());
    String total = dinero(t.total().monto());
    String porcentaje = t.porcentajeIva().setScale(2, RoundingMode.HALF_UP).toPlainString();

    ObjectNode c = json.createObjectNode();
    c.put("resolution_number", s.resolucion());
    c.put("prefix", s.prefijo());
    c.put("document_number", String.valueOf(s.numero()));
    c.put("date", s.fecha().atZone(BOGOTA).toLocalDate().toString());
    c.put("time", s.fecha().atZone(BOGOTA).toLocalTime().withNano(0).toString());
    c.put("operation_type_id", 1);
    c.put("type_document_id", 1);
    c.put("graphic_representation", 1);
    c.put("send_email", 0);
    c.putArray("payments")
        .addObject()
        .put("payment_method_id", 1)
        .put("means_payment_id", 10)
        .put("value_paid", total);
    ObjectNode cliente = c.putObject("customer").put("country_id", "45");
    if (s.adquirente() == null) {
      cliente
          .put("company_name", "Consumidor final")
          .put("dni", CONSUMIDOR_FINAL_DNI)
          .put("identity_document_id", "13");
    } else {
      // Pendiente de confirmar con MATIAS: si su catálogo usa los códigos DIAN de tipo de
      // documento.
      cliente
          .put("company_name", s.adquirente().nombre())
          .put("dni", s.adquirente().documento().replaceAll("-\\d$", ""))
          .put("identity_document_id", s.adquirente().tipoDocumento().codigoDian());
      s.adquirente().correoOpcional().ifPresent(correo -> cliente.put("email", correo));
    }
    ObjectNode linea = c.putArray("lines").addObject();
    linea
        .put("invoiced_quantity", "1")
        .put("quantity_units_id", "1093")
        .put("line_extension_amount", subtotal)
        .put("free_of_charge_indicator", false)
        .put("description", s.descripcionServicio())
        .put("code", "SERVICIO")
        .put("type_item_identifications_id", "4")
        .put("reference_price_id", "1")
        .put("price_amount", subtotal)
        .put("base_quantity", "1");
    impuesto(linea.putArray("tax_totals").addObject(), iva, subtotal, porcentaje);
    c.putObject("legal_monetary_totals")
        .put("line_extension_amount", subtotal)
        .put("tax_exclusive_amount", subtotal)
        .put("tax_inclusive_amount", total)
        .put("payable_amount", total);
    impuesto(c.putArray("tax_totals").addObject(), iva, subtotal, porcentaje);
    return c;
  }

  private static void impuesto(ObjectNode n, String iva, String base, String porcentaje) {
    n.put("tax_id", "1")
        .put("tax_amount", iva)
        .put("taxable_amount", base)
        .put("percent", porcentaje);
  }

  ResultadoEmision leer(JsonNode r) {
    JsonNode respuesta = r.path("response");
    String codigo = respuesta.path("StatusCode").asText("");
    return switch (codigo) {
      case "00" ->
          ResultadoEmision.aceptada(
              r.path("XmlDocumentKey").asText(respuesta.path("XmlDocumentKey").asText(null)),
              r.path("pdf").path("url").isTextual() ? r.path("pdf").path("url").asText() : null);
      case "99" -> ResultadoEmision.con(Resultado.RECHAZADA, motivoRechazo(respuesta));
      case "98" ->
          ResultadoEmision.con(Resultado.EN_PROCESO, "La DIAN aún está procesando la factura");
      default -> ResultadoEmision.con(Resultado.ERROR, "Respuesta inesperada del proveedor");
    };
  }

  private static String motivoRechazo(JsonNode respuesta) {
    List<String> errores = new ArrayList<>();
    respuesta.path("ErrorMessage").path("string").forEach(e -> errores.add(e.asText()));
    if (errores.isEmpty()) {
      errores.add(respuesta.path("StatusDescription").asText("Rechazada por la DIAN"));
    }
    return String.join(" · ", errores);
  }

  private static ResultadoEmision porCodigoHttp(HttpStatusCodeException e) {
    int status = e.getStatusCode().value();
    String cuerpo = e.getResponseBodyAsString();
    if (status == 409
        || status == 503
        || (status == 500 && cuerpo.contains("DOCUMENT_POSSIBLY_SENT"))) {
      return ResultadoEmision.con(
          Resultado.EN_PROCESO,
          "No se sabe si la DIAN la recibió: se consultará antes de reenviar");
    }
    if (status == 422) {
      return ResultadoEmision.con(
          Resultado.RECHAZADA, "Datos de la factura incompletos o inválidos");
    }
    if (status == 401 || status == 402) {
      return ResultadoEmision.con(
          Resultado.ERROR, "Credenciales o paquete de documentos del proveedor no válidos");
    }
    return ResultadoEmision.con(Resultado.ERROR, "El proveedor respondió con error " + status);
  }

  private static String dinero(BigDecimal valor) {
    return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }
}
