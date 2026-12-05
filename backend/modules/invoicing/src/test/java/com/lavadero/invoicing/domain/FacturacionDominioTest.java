package com.lavadero.invoicing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.model.EstadoFactura;
import com.lavadero.invoicing.domain.model.Factura;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FacturacionDominioTest {

  private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");
  private static final UUID TENANT = UUID.randomUUID();

  @Test
  void elIvaSeSacaDelPrecioYLaSumaCuadraAlCentavo() {
    TotalesFactura t =
        TotalesFactura.desdePrecioConIva(Money.cop(new BigDecimal("25000")), new BigDecimal("19"));

    assertThat(t.subtotal().monto()).isEqualByComparingTo("21008.40");
    assertThat(t.iva().monto()).isEqualByComparingTo("3991.60");
    assertThat(t.subtotal().sumar(t.iva()).monto()).isEqualByComparingTo("25000");
  }

  @Test
  void sinIvaElSubtotalEsElTotal() {
    TotalesFactura t =
        TotalesFactura.desdePrecioConIva(Money.cop(new BigDecimal("15000")), BigDecimal.ZERO);

    assertThat(t.subtotal().monto()).isEqualByComparingTo("15000");
    assertThat(t.iva().monto()).isEqualByComparingTo("0");
  }

  @Test
  void cadaFacturaTomaElSiguienteNumeroHastaAgotarElRango() {
    DatosFiscales datos = datos(1, 2);

    assertThat(datos.tomarNumero(AHORA)).isEqualTo(1);
    assertThat(datos.tomarNumero(AHORA)).isEqualTo(2);
    assertThat(datos.numerosDisponibles()).isZero();
    assertThatThrownBy(() -> datos.tomarNumero(AHORA))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Se acabó el rango");
  }

  @Test
  void editarLosDatosNoReiniciaLaNumeracion() {
    DatosFiscales antes = datos(1, 100);
    antes.tomarNumero(AHORA);
    antes.tomarNumero(AHORA);

    DatosFiscales despues =
        DatosFiscales.configurar(
            TENANT,
            "900123456-7",
            "Nuevo nombre S.A.S.",
            "18760000001",
            "sett",
            1,
            100,
            new BigDecimal("19"),
            antes,
            2,
            AHORA);

    assertThat(despues.getSiguienteNumero()).isEqualTo(3);
    assertThat(despues.getPrefijo()).isEqualTo("SETT");
  }

  @Test
  void unNitMalEscritoSeRechazaConUnMensajeClaro() {
    assertThatThrownBy(
            () ->
                DatosFiscales.configurar(
                    TENANT,
                    "abc",
                    "X",
                    "18760000001",
                    "SETT",
                    1,
                    10,
                    BigDecimal.TEN,
                    null,
                    0,
                    AHORA))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("NIT");
  }

  @Test
  void unaFacturaRechazadaSePuedeReintentarPeroUnaAceptadaYaNoCambia() {
    Factura factura = factura();
    factura.rechazar("FAD06: esquema inválido", AHORA);
    assertThat(factura.getEstado().reintentable()).isTrue();

    factura.aceptar("cufe123", null, AHORA);

    assertThat(factura.getEstado()).isEqualTo(EstadoFactura.ACEPTADA);
    assertThat(factura.getMotivo()).isEmpty();
    assertThatThrownBy(() -> factura.rechazar("otra cosa", AHORA))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void mientrasUnEnvioEstaEnCursoNoSePuedeEnviarOtraVez() {
    Duration turno = Duration.ofMinutes(2);
    Factura recienCreada = factura();
    assertThat(recienCreada.puedeEnviarse(AHORA.plusSeconds(30), turno)).isFalse();
    assertThat(recienCreada.puedeEnviarse(AHORA.plusSeconds(121), turno)).isTrue();

    Factura enviandose = factura();
    enviandose.tomarTurnoDeEnvio(AHORA.plusSeconds(200));
    assertThat(enviandose.getEstado()).isEqualTo(EstadoFactura.EN_PROCESO);
    assertThat(enviandose.puedeEnviarse(AHORA.plusSeconds(260), turno)).isFalse();
  }

  @Test
  void unaRechazadaSePuedeReenviarDeInmediatoYUnaAceptadaNunca() {
    Duration turno = Duration.ofMinutes(2);
    Factura rechazada = factura();
    rechazada.rechazar("FAD06", AHORA);
    assertThat(rechazada.puedeEnviarse(AHORA, turno)).isTrue();

    Factura aceptada = factura();
    aceptada.aceptar("cufe", null, AHORA);
    assertThat(aceptada.puedeEnviarse(AHORA.plusSeconds(3600), turno)).isFalse();
  }

  @Test
  void elNumeroCompletoLlevaElPrefijo() {
    assertThat(factura().numeroCompleto()).isEqualTo("SETT7");
  }

  @Test
  void elDocumentoDelClienteSeValidaSegunSuTipo() {
    assertThat(
            new Adquirente(Adquirente.TipoDocumento.NIT, "900.123.456-7", "Empresa SAS", "a@b.co")
                .documento())
        .isEqualTo("900123456-7");
    assertThatThrownBy(() -> new Adquirente(Adquirente.TipoDocumento.CC, "12AB", "Ana", null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new Adquirente(Adquirente.TipoDocumento.CC, "1020304050", "Ana", "no-es-correo"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("correo");
  }

  @Test
  void volverAUnPrefijoYaUsadoSigueDespuesDeLaUltimaFacturaEmitida() {
    DatosFiscales conOtroPrefijo = configurar("OTRO", 1, 100, datos(1, 100), 0);

    DatosFiscales deVuelta = configurar("SETT", 1, 100, conOtroPrefijo, 40);

    assertThat(deVuelta.getSiguienteNumero()).isEqualTo(41);
  }

  @Test
  void cambiarElRangoNoBajaElConsecutivoPorDebajoDeLoYaEmitido() {
    DatosFiscales antes = datos(1, 100);

    DatosFiscales despues = configurar("SETT", 1, 500, antes, 70);

    assertThat(despues.getSiguienteNumero()).isEqualTo(71);
  }

  @Test
  void unRangoNuevoPorEncimaDeLoEmitidoEmpiezaEnSuInicio() {
    assertThat(configurar("SETT", 1000, 2000, datos(1, 100), 70).getSiguienteNumero())
        .isEqualTo(1000);
  }

  private static DatosFiscales configurar(
      String prefijo, long desde, long hasta, DatosFiscales anteriores, long ultimoEmitido) {
    return DatosFiscales.configurar(
        TENANT,
        "900123456-7",
        "Lavadero S.A.S.",
        "18760000001",
        prefijo,
        desde,
        hasta,
        new BigDecimal("19"),
        anteriores,
        ultimoEmitido,
        AHORA);
  }

  private static DatosFiscales datos(long desde, long hasta) {
    return DatosFiscales.configurar(
        TENANT,
        "900123456-7",
        "Lavadero S.A.S.",
        "18760000001",
        "SETT",
        desde,
        hasta,
        new BigDecimal("19"),
        null,
        0,
        AHORA);
  }

  private static Factura factura() {
    return Factura.pendiente(
        TENANT,
        UUID.randomUUID(),
        UUID.randomUUID(),
        "SETT",
        7,
        TotalesFactura.desdePrecioConIva(Money.cop(new BigDecimal("25000")), new BigDecimal("19")),
        null,
        AHORA);
  }
}
