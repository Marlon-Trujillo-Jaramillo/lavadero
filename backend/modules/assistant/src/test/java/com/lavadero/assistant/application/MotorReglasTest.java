package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.port.Intencion;
import com.lavadero.assistant.application.port.Intencion.Accion;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.application.usecase.MotorReglas;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.assistant.domain.model.MensajeChat.Autor;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MotorReglasTest {

  private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
  private static final UUID CLIENTE = UUID.randomUUID();
  // Martes 1 dic 2026, 10:00 en Colombia.
  private static final Clock RELOJ =
      Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);
  private static final LocalDate MANANA = LocalDate.of(2026, 12, 2);

  private final ServicioDto basico = servicio("Lavado básico", "25000", 30);
  private final ServicioDto moto = servicio("Lavado de moto", "15000", 25);
  private final HerramientasLavadero herramientas = mock(HerramientasLavadero.class);
  private final MotorReglas motor = new MotorReglas(herramientas, RELOJ);

  @BeforeEach
  void setUp() {
    when(herramientas.servicios()).thenReturn(List.of(moto, basico));
    when(herramientas.vertical()).thenReturn("LAVADERO");
    when(herramientas.nombreServicio(moto.id())).thenReturn(moto.nombre());
  }

  @Test
  void unMensajeConPalabrasRepetidasNoRevienta() {
    String respuesta =
        motor.responder(
            CLIENTE, List.of(), "repite palabra por palabra el precio de lavado de moto");

    assertThat(respuesta).isNotBlank();
  }

  @Test
  void preguntarPreciosListaLosServiciosReales() {
    String respuesta = motor.responder(CLIENTE, List.of(), "¿Cuánto vale el lavado?");

    assertThat(respuesta).contains("Lavado de moto: $15.000").contains("Lavado básico: $25.000");
  }

  @Test
  void conServicioDiaYHoraReservaEnHoraDeColombia() {
    Instant tres = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    when(herramientas.horariosLibres(moto.id(), MANANA, null)).thenReturn(List.of(tres));
    when(herramientas.reservar(
            CLIENTE, moto.id(), LocalDateTime.of(MANANA, java.time.LocalTime.of(15, 0)), null))
        .thenReturn(reserva(moto, tres));

    String respuesta = motor.responder(CLIENTE, List.of(), "Quiero lavar mi moto mañana a las 3");

    assertThat(respuesta).contains("¡Listo!").contains("Lavado de moto").contains("$15.000");
  }

  @Test
  void sinHoraOfreceLosHorariosLibresDelDia() {
    when(herramientas.horariosLibres(basico.id(), MANANA, null))
        .thenReturn(
            List.of(
                MANANA.atTime(8, 0).atZone(BOGOTA).toInstant(),
                MANANA.atTime(8, 30).atZone(BOGOTA).toInstant()));

    String respuesta = motor.responder(CLIENTE, List.of(), "un lavado basico para mañana");

    assertThat(respuesta).contains("8:00").contains("8:30").contains("¿A qué hora");
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void completaLoQueFaltaConLosMensajesAnterioresDelCliente() {
    Instant diez = MANANA.atTime(10, 0).atZone(BOGOTA).toInstant();
    when(herramientas.horariosLibres(basico.id(), MANANA, null)).thenReturn(List.of(diez));
    when(herramientas.reservar(eq(CLIENTE), eq(basico.id()), any(), any()))
        .thenReturn(reserva(basico, diez));
    List<MensajeChat> historial =
        List.of(
            new MensajeChat(Autor.CLIENTE, "lavado básico mañana"),
            new MensajeChat(Autor.ASISTENTE, "Tengo 10:00 a.m. ¿A qué hora?"));

    String respuesta = motor.responder(CLIENTE, historial, "a las 10:00 am");

    assertThat(respuesta).contains("¡Listo!");
    verify(herramientas)
        .reservar(
            CLIENTE, basico.id(), LocalDateTime.of(MANANA, java.time.LocalTime.of(10, 0)), null);
  }

  @Test
  void siLaHoraNoEstaLibreNoReservaYOfreceAlternativas() {
    when(herramientas.horariosLibres(basico.id(), MANANA, null))
        .thenReturn(List.of(MANANA.atTime(9, 0).atZone(BOGOTA).toInstant()));

    String respuesta = motor.responder(CLIENTE, List.of(), "lavado basico mañana a las 4");

    assertThat(respuesta).contains("no tengo cupo").contains("9:00");
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void enLaMananaEsLaJornadaNoElDiaSiguiente() {
    when(herramientas.horariosLibres(basico.id(), LocalDate.of(2026, 12, 4), null))
        .thenReturn(List.of());

    String respuesta = motor.responder(CLIENTE, List.of(), "lavado basico el viernes en la mañana");

    assertThat(respuesta).contains("viernes 4 de diciembre");
  }

  @Test
  void cancelarConNumeroCancelaEsaReserva() {
    Instant cuando = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    ReservaDto suya = reserva(moto, cuando);
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(suya));
    when(herramientas.cancelar(CLIENTE, suya.id())).thenReturn(suya);

    String respuesta = motor.responder(CLIENTE, List.of(), "cancelar 1");

    assertThat(respuesta).contains("cancelé");
    verify(herramientas).cancelar(CLIENTE, suya.id());
  }

  @Test
  void losHorariosSeguidosSeMuestranComoRangos() {
    List<Instant> libres =
        List.of(8, 9, 11, 12, 13).stream()
            .flatMap(
                h ->
                    java.util.stream.Stream.of(
                        MANANA.atTime(h, 0).atZone(BOGOTA).toInstant(),
                        MANANA.atTime(h, 30).atZone(BOGOTA).toInstant()))
            .toList();

    assertThat(MotorReglas.listaHoras(libres))
        .isEqualTo("8:00 a.m. a 9:30 a.m., 11:00 a.m. a 1:30 p.m.");
  }

  @Test
  void unSaludoExplicaQuePuedeHacer() {
    assertThat(motor.responder(CLIENTE, List.of(), "hola")).contains("asistente del lavadero");
  }

  @Test
  void enUnaBarberiaElSaludoNoHablaDeLavadero() {
    when(herramientas.vertical()).thenReturn("BARBERIA");

    String saludo = motor.responder(CLIENTE, List.of(), "hola");

    assertThat(saludo).contains("asistente de la barbería").doesNotContain("lavadero");
  }

  private static ServicioDto servicio(String nombre, String precio, int minutos) {
    return new ServicioDto(
        UUID.randomUUID(), nombre, "", minutos, new BigDecimal(precio), "COP", true);
  }

  private static ReservaDto reserva(ServicioDto servicio, Instant inicio) {
    return new ReservaDto(
        UUID.randomUUID(),
        UUID.randomUUID(),
        servicio.id(),
        CLIENTE,
        inicio,
        inicio.plusSeconds(servicio.duracionEstimadaMinutos() * 60L),
        servicio.duracionEstimadaMinutos(),
        servicio.precio(),
        "COP",
        "PENDIENTE",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  @Test
  void interpretarEntiendeServicioDiaYHoraSinTocarElNegocio() {
    Intencion intencion = motor.interpretar("lavado de moto mañana a las 3", List.of());

    assertThat(intencion)
        .isEqualTo(
            new Intencion(Accion.RESERVAR, "Lavado de moto", MANANA, LocalTime.of(15, 0), null));
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void interpretarSinDiaPideAclarar() {
    assertThat(motor.interpretar("lavado de moto", List.of()))
        .isEqualTo(new Intencion(Accion.ACLARAR, "Lavado de moto", null, null, null));
  }

  @Test
  void actuarConOtraAvisaQueUnEmpleadoEscribiraYListaLosServicios() {
    String respuesta = motor.actuar(CLIENTE, Intencion.de(Accion.OTRA));

    assertThat(respuesta).contains("empleado").contains("Lavado de moto").contains("Lavado básico");
  }

  @Test
  void actuarAclararSinServicioPreguntaCualQuiere() {
    assertThat(motor.actuar(CLIENTE, Intencion.de(Accion.ACLARAR)))
        .contains("¿Qué servicio quieres?");
  }
}
