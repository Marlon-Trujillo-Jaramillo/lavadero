package com.lavadero.invoicing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.invoicing.application.command.FacturarReservaCommand;
import com.lavadero.invoicing.application.dto.FacturaDto;
import com.lavadero.invoicing.application.port.EmisorFacturas;
import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.application.port.SolicitudEmision;
import com.lavadero.invoicing.application.usecase.FacturarReservaUseCase;
import com.lavadero.invoicing.application.usecase.TransaccionesFactura;
import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.model.Factura;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.ObtenerReservaUseCase;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.domain.Money;
import com.lavadero.shared.security.AlcanceSucursal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FacturarReservaUseCaseTest {

  private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");
  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID SERVICIO = UUID.randomUUID();

  private final ObtenerReservaUseCase obtenerReserva = mock(ObtenerReservaUseCase.class);
  private final ObtenerServicioPorIdUseCase obtenerServicio =
      mock(ObtenerServicioPorIdUseCase.class);
  private final FacturaRepository facturas = mock(FacturaRepository.class);
  private final TransaccionesFactura transacciones = mock(TransaccionesFactura.class);
  private final EmisorFacturas emisor = mock(EmisorFacturas.class);
  private final FacturarReservaUseCase useCase =
      new FacturarReservaUseCase(obtenerReserva, obtenerServicio, facturas, transacciones, emisor);
  private final DatosFiscales datos =
      DatosFiscales.configurar(
          TENANT,
          "900123456-7",
          "Lavadero S.A.S.",
          "18760000001",
          "SETT",
          1,
          100,
          new BigDecimal("19"),
          null,
          0,
          AHORA);

  @BeforeEach
  void setUp() {
    when(transacciones.datosFiscales()).thenReturn(datos);
    when(obtenerServicio.execute(SERVICIO))
        .thenReturn(
            new ServicioDto(
                SERVICIO, "Lavado básico", "", 30, new BigDecimal("25000"), "COP", true));
    when(transacciones.registrar(any(), any()))
        .thenAnswer(
            inv -> {
              Factura f = facturaPendiente(7);
              ResultadoEmision r = inv.getArgument(1);
              if (r.resultado() == ResultadoEmision.Resultado.ACEPTADA) {
                f.aceptar(r.cufe(), null, AHORA);
              } else {
                f.rechazar(r.motivo(), AHORA);
              }
              return f;
            });
  }

  @Test
  void soloSeFacturanServiciosCompletados() {
    ReservaDto pendiente = reserva("PENDIENTE");
    when(obtenerReserva.execute(any())).thenReturn(pendiente);

    assertThatThrownBy(() -> useCase.execute(comando(pendiente)))
        .isInstanceOf(ValidationException.class);
    verify(emisor, never()).emitir(any());
  }

  @Test
  void laPrimeraVezReservaNumeroYEnviaConElServicioYLosTotales() {
    ReservaDto completada = reserva("COMPLETADA");
    when(obtenerReserva.execute(any())).thenReturn(completada);
    when(facturas.findByReservaId(completada.id())).thenReturn(Optional.empty());
    when(transacciones.reservarNumero(
            eq(completada.id()), eq(completada.sucursalId()), any(), any()))
        .thenReturn(facturaPendiente(7));
    when(emisor.emitir(any())).thenReturn(ResultadoEmision.aceptada("cufe-abc", null));

    FacturaDto factura = useCase.execute(comando(completada));

    ArgumentCaptor<SolicitudEmision> enviada = ArgumentCaptor.forClass(SolicitudEmision.class);
    verify(emisor).emitir(enviada.capture());
    assertThat(enviada.getValue().numero()).isEqualTo(7);
    assertThat(enviada.getValue().descripcionServicio())
        .isEqualTo("Servicio de lavado: Lavado básico");
    assertThat(enviada.getValue().totales().total().monto()).isEqualByComparingTo("25000");
    assertThat(factura.estado()).isEqualTo("ACEPTADA");
    assertThat(factura.cufe()).isEqualTo("cufe-abc");
  }

  @Test
  void siYaFueAceptadaLaDevuelveSinVolverAEnviar() {
    ReservaDto completada = reserva("COMPLETADA");
    Factura aceptada = facturaPendiente(7);
    aceptada.aceptar("cufe-abc", null, AHORA);
    when(obtenerReserva.execute(any())).thenReturn(completada);
    when(facturas.findByReservaId(completada.id())).thenReturn(Optional.of(aceptada));

    assertThat(useCase.execute(comando(completada)).numero()).isEqualTo("SETT7");
    verify(emisor, never()).emitir(any());
    verify(transacciones, never()).reservarNumero(any(), any(), any(), any());
  }

  @Test
  void unaRechazadaSeReenviaConElMismoNumero() {
    ReservaDto completada = reserva("COMPLETADA");
    Factura rechazada = facturaPendiente(7);
    rechazada.rechazar("FAD06", AHORA);
    when(obtenerReserva.execute(any())).thenReturn(completada);
    when(facturas.findByReservaId(completada.id())).thenReturn(Optional.of(rechazada));
    when(transacciones.tomarTurnoDeEnvio(rechazada.getId())).thenReturn(Optional.of(rechazada));
    when(emisor.emitir(any())).thenReturn(ResultadoEmision.aceptada("cufe-abc", null));

    useCase.execute(comando(completada));

    ArgumentCaptor<SolicitudEmision> enviada = ArgumentCaptor.forClass(SolicitudEmision.class);
    verify(emisor).emitir(enviada.capture());
    assertThat(enviada.getValue().numero()).isEqualTo(7);
    verify(transacciones, never()).reservarNumero(any(), any(), any(), any());
  }

  @Test
  void aNombreDelClienteLlevaSusDatosHastaElProveedor() {
    ReservaDto completada = reserva("COMPLETADA");
    Adquirente ana =
        new Adquirente(Adquirente.TipoDocumento.CC, "1.020.304.050", "Ana Pérez", null);
    Factura conCliente =
        Factura.pendiente(
            TENANT,
            UUID.randomUUID(),
            completada.id(),
            "SETT",
            9,
            TotalesFactura.desdePrecioConIva(
                Money.cop(new BigDecimal("25000")), new BigDecimal("19")),
            ana,
            AHORA);
    when(obtenerReserva.execute(any())).thenReturn(completada);
    when(facturas.findByReservaId(completada.id())).thenReturn(Optional.empty());
    when(transacciones.reservarNumero(any(), any(), any(), eq(ana))).thenReturn(conCliente);
    when(emisor.emitir(any())).thenReturn(ResultadoEmision.aceptada("cufe", null));

    useCase.execute(
        new FacturarReservaCommand(completada.id(), AlcanceSucursal.todoElTenant(), ana));

    ArgumentCaptor<SolicitudEmision> enviada = ArgumentCaptor.forClass(SolicitudEmision.class);
    verify(emisor).emitir(enviada.capture());
    assertThat(enviada.getValue().adquirente().documento()).isEqualTo("1020304050");
    assertThat(enviada.getValue().adquirente().nombre()).isEqualTo("Ana Pérez");
  }

  @Test
  void siOtroEnvioDeLaMismaFacturaEstaEnCursoNoLaVuelveAEnviar() {
    ReservaDto completada = reserva("COMPLETADA");
    Factura enCurso = facturaPendiente(7);
    when(obtenerReserva.execute(any())).thenReturn(completada);
    when(facturas.findByReservaId(completada.id())).thenReturn(Optional.of(enCurso));
    when(transacciones.tomarTurnoDeEnvio(enCurso.getId())).thenReturn(Optional.empty());
    when(facturas.findById(enCurso.getId())).thenReturn(Optional.of(enCurso));

    assertThat(useCase.execute(comando(completada)).estado()).isEqualTo("PENDIENTE");
    verify(emisor, never()).emitir(any());
  }

  private static FacturarReservaCommand comando(ReservaDto r) {
    return new FacturarReservaCommand(r.id(), AlcanceSucursal.todoElTenant());
  }

  private static Factura facturaPendiente(long numero) {
    return Factura.pendiente(
        TENANT,
        UUID.randomUUID(),
        UUID.randomUUID(),
        "SETT",
        numero,
        TotalesFactura.desdePrecioConIva(Money.cop(new BigDecimal("25000")), new BigDecimal("19")),
        null,
        AHORA);
  }

  private static ReservaDto reserva(String estado) {
    return new ReservaDto(
        UUID.randomUUID(),
        UUID.randomUUID(),
        SERVICIO,
        UUID.randomUUID(),
        AHORA,
        AHORA.plusSeconds(1800),
        30,
        new BigDecimal("25000"),
        "COP",
        estado,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
