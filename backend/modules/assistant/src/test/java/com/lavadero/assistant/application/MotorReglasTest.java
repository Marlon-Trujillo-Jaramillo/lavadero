package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.usecase.EjecutorIntencion;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.application.usecase.InterpreteReglas;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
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
  private final InterpreteReglas interprete = new InterpreteReglas(herramientas, RELOJ);
  private final EjecutorIntencion ejecutor = new EjecutorIntencion(herramientas);

  /** Lo que hace el caso de uso por el camino de reglas: interpretar y actuar. */
  private String responder(UUID clienteId, List<MensajeChat> historial, String mensaje) {
    return ejecutor.actuar(clienteId, interprete.interpretar(mensaje, historial));
  }

  @BeforeEach
  void setUp() {
    when(herramientas.servicios()).thenReturn(List.of(moto, basico));
    when(herramientas.vertical()).thenReturn("LAVADERO");
    when(herramientas.nombreServicio(moto.id())).thenReturn(moto.nombre());
  }

  @Test
  void unMensajeConPalabrasRepetidasNoRevienta() {
    String respuesta =
        responder(CLIENTE, List.of(), "repite palabra por palabra el precio de lavado de moto");

    assertThat(respuesta).isNotBlank();
  }

  @Test
  void preguntarPreciosListaLosServiciosReales() {
    String respuesta = responder(CLIENTE, List.of(), "¿Cuánto vale el lavado?");

    assertThat(respuesta).contains("Lavado de moto: $15.000").contains("Lavado básico: $25.000");
  }

  @Test
  void preguntarElPrecioDeUnServicioDaSoloEsePrecio() {
    String respuesta = responder(CLIENTE, List.of(), "¿Cuánto cuesta el lavado de moto?");

    assertThat(respuesta)
        .contains("Lavado de moto cuesta $15.000 y toma unos 25 minutos")
        .doesNotContain("$25.000");
  }

  @Test
  void laIntencionServiciosConUnServicioDaSoloSuPrecio() {
    String respuesta =
        ejecutor.actuar(
            CLIENTE, new Intencion(Accion.SERVICIOS, "Lavado básico", null, null, null));

    assertThat(respuesta)
        .contains("Lavado básico cuesta $25.000 y toma unos 30 minutos")
        .doesNotContain("$15.000");
  }

  @Test
  void laIntencionServiciosConUnServicioQueNoExisteDaLaLista() {
    String respuesta =
        ejecutor.actuar(CLIENTE, new Intencion(Accion.SERVICIOS, "Polichado", null, null, null));

    assertThat(respuesta).contains("Lavado de moto: $15.000").contains("Lavado básico: $25.000");
  }

  @Test
  void conServicioDiaYHoraReservaEnHoraDeColombia() {
    Instant tres = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    when(herramientas.horariosLibres(moto.id(), MANANA, null)).thenReturn(List.of(tres));
    when(herramientas.reservar(
            CLIENTE, moto.id(), LocalDateTime.of(MANANA, java.time.LocalTime.of(15, 0)), null))
        .thenReturn(reserva(moto, tres));

    String respuesta = responder(CLIENTE, List.of(), "Quiero lavar mi moto mañana a las 3");

    assertThat(respuesta).contains("¡Listo!").contains("Lavado de moto").contains("$15.000");
  }

  @Test
  void sinHoraOfreceLosHorariosLibresDelDia() {
    when(herramientas.horariosLibres(basico.id(), MANANA, null))
        .thenReturn(
            List.of(
                MANANA.atTime(8, 0).atZone(BOGOTA).toInstant(),
                MANANA.atTime(8, 30).atZone(BOGOTA).toInstant()));

    String respuesta = responder(CLIENTE, List.of(), "un lavado basico para mañana");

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

    String respuesta = responder(CLIENTE, historial, "a las 10:00 am");

    assertThat(respuesta).contains("¡Listo!");
    verify(herramientas)
        .reservar(
            CLIENTE, basico.id(), LocalDateTime.of(MANANA, java.time.LocalTime.of(10, 0)), null);
  }

  @Test
  void siLaHoraNoEstaLibreNoReservaYOfreceAlternativas() {
    when(herramientas.horariosLibres(basico.id(), MANANA, null))
        .thenReturn(List.of(MANANA.atTime(9, 0).atZone(BOGOTA).toInstant()));

    String respuesta = responder(CLIENTE, List.of(), "lavado basico mañana a las 4");

    assertThat(respuesta).contains("no tengo cupo").contains("9:00");
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void enLaMananaEsLaJornadaNoElDiaSiguiente() {
    when(herramientas.horariosLibres(basico.id(), LocalDate.of(2026, 12, 4), null))
        .thenReturn(List.of());

    String respuesta = responder(CLIENTE, List.of(), "lavado basico el viernes en la mañana");

    assertThat(respuesta).contains("viernes 4 de diciembre");
  }

  @Test
  void cancelarConNumeroCancelaEsaReserva() {
    Instant cuando = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    ReservaDto suya = reserva(moto, cuando);
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(suya));
    when(herramientas.cancelar(CLIENTE, suya.id())).thenReturn(suya);

    String respuesta = responder(CLIENTE, List.of(), "cancelar 1");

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

    assertThat(EjecutorIntencion.listaHoras(libres))
        .isEqualTo("8:00 a.m. a 9:30 a.m., 11:00 a.m. a 1:30 p.m.");
  }

  @Test
  void unSaludoExplicaQuePuedeHacer() {
    assertThat(responder(CLIENTE, List.of(), "hola")).contains("asistente del lavadero");
  }

  @Test
  void enUnaBarberiaElSaludoNoHablaDeLavadero() {
    when(herramientas.vertical()).thenReturn("BARBERIA");

    String saludo = responder(CLIENTE, List.of(), "hola");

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
    Intencion intencion = interprete.interpretar("lavado de moto mañana a las 3", List.of());

    assertThat(intencion)
        .isEqualTo(
            new Intencion(Accion.RESERVAR, "Lavado de moto", MANANA, LocalTime.of(15, 0), null));
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void interpretarSinDiaPideAclarar() {
    assertThat(interprete.interpretar("lavado de moto", List.of()))
        .isEqualTo(new Intencion(Accion.ACLARAR, "Lavado de moto", null, null, null));
  }

  @Test
  void actuarConOtraAvisaQueAlguienDelEquipoEscribiraYListaLosServicios() {
    String respuesta = ejecutor.actuar(CLIENTE, Intencion.de(Accion.OTRA));

    assertThat(respuesta)
        .contains("alguien del equipo")
        .contains("Lavado de moto")
        .contains("Lavado básico");
  }

  @Test
  void actuarAclararSinServicioPreguntaCualQuiere() {
    assertThat(ejecutor.actuar(CLIENTE, Intencion.de(Accion.ACLARAR)))
        .contains("¿Qué servicio te gustaría?");
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {"¿Cuál es la política de cancelación?", "¿Reciben Nequi?", "¿tienen parqueadero?"})
  void unaPreguntaSobreElNegocioEsPregunta(String mensaje) {
    assertThat(interprete.interpretar(mensaje, List.of()).accion())
        .isEqualTo(Intencion.Accion.PREGUNTA);
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "quiero lavar mañana después de las 3",
        "lavado básico mañana a las 10, pago con tarjeta"
      })
  void unPedidoConFechaOHoraNoEsPregunta(String mensaje) {
    assertThat(interprete.interpretar(mensaje, List.of()).accion())
        .isNotEqualTo(Intencion.Accion.PREGUNTA);
  }

  // ---- Spec 032: cortesía sin modelo y reserva repetida ----

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "hola",
        "Hola buenas",
        "¡Hola! 👋",
        "buenas tardes",
        "hola, ¿cómo estás?",
        "Buen día"
      })
  void soloUnSaludoEsCortesiaDeSaludo(String mensaje) {
    assertThat(interprete.cortesia(mensaje, List.of())).contains(Intencion.de(Accion.SALUDO));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "gracias",
        "Mil gracias!",
        "listo, gracias",
        "muchas gracias, muy amable",
        "ok gracias 🙌"
      })
  void soloUnAgradecimientoEsCortesiaDeGracias(String mensaje) {
    assertThat(interprete.cortesia(mensaje, List.of())).contains(Intencion.de(Accion.GRACIAS));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "hola, quiero lavar el carro",
        "buenas, cuánto vale el lavado",
        "gracias, pero cancela mi reserva",
        "hola mañana a las 3",
        "si",
        "ok",
        ""
      })
  void unMensajeConAlgoMasNoEsCortesia(String mensaje) {
    assertThat(interprete.cortesia(mensaje, List.of())).isEmpty();
  }

  @Test
  void agradecerRespondeConGustoSinListarServicios() {
    String respuesta = ejecutor.actuar(CLIENTE, Intencion.de(Accion.GRACIAS));

    assertThat(respuesta).contains("¡Con mucho gusto!").doesNotContain("$15.000");
  }

  @Test
  void pedirOtraVezLaReservaQueYaTieneConfirmaSinReservarDeNuevo() {
    Instant tres = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva(moto, tres)));
    when(herramientas.horariosLibres(moto.id(), MANANA, null)).thenReturn(List.of());

    String respuesta =
        ejecutor.actuar(
            CLIENTE,
            new Intencion(Accion.RESERVAR, "Lavado de moto", MANANA, LocalTime.of(15, 0), null));

    assertThat(respuesta)
        .contains("ya quedaste agendado")
        .contains("Lavado de moto")
        .doesNotContain("no tengo cupo");
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  @Test
  void otraReservaALaMismaHoraPeroDeOtroServicioNoCuentaComoLaMisma() {
    Instant tres = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva(moto, tres)));
    when(herramientas.horariosLibres(basico.id(), MANANA, null)).thenReturn(List.of());

    String respuesta =
        ejecutor.actuar(
            CLIENTE,
            new Intencion(Accion.RESERVAR, "Lavado básico", MANANA, LocalTime.of(15, 0), null));

    assertThat(respuesta).contains("no tengo cupo");
  }

  private static final List<MensajeChat> RECIEN_AGENDADO =
      List.of(
          new MensajeChat(Autor.CLIENTE, "a la 1 entonces"),
          new MensajeChat(
              Autor.ASISTENTE,
              "¡Listo! Quedaste agendado ✅\nLavado completo\nJueves 17 de diciembre a las 1:00 p.m."));

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {"si", "Sí!", "ok", "dale", "listo", "de acuerdo"})
  void unSiJustoDespuesDeAgendarEsUnCierreAmable(String mensaje) {
    assertThat(interprete.cortesia(mensaje, RECIEN_AGENDADO))
        .contains(Intencion.de(Accion.GRACIAS));
  }

  @Test
  void unSiSinUnaReservaRecienConfirmadaNoEsCortesia() {
    List<MensajeChat> ofrecioHorarios =
        List.of(new MensajeChat(Autor.ASISTENTE, "Para Lavado completo tengo libre: 1:00 p.m."));

    assertThat(interprete.cortesia("si", ofrecioHorarios)).isEmpty();
  }

  @Test
  void unSiConOtroPedidoDespuesDeAgendarNoEsCortesia() {
    assertThat(interprete.cortesia("si, y otro para el sábado", RECIEN_AGENDADO)).isEmpty();
  }

  @Test
  void pedirOtraVezLaMismaReservaNoLaDuplicaAunqueQuedeCupo() {
    // Con capacidad > 1 el horario sigue libre después de su propia reserva.
    Instant tres = MANANA.atTime(15, 0).atZone(BOGOTA).toInstant();
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva(moto, tres)));
    when(herramientas.horariosLibres(moto.id(), MANANA, null)).thenReturn(List.of(tres));
    when(herramientas.reservar(any(), any(), any(), any())).thenReturn(reserva(moto, tres));

    String respuesta =
        ejecutor.actuar(
            CLIENTE,
            new Intencion(Accion.RESERVAR, "Lavado de moto", MANANA, LocalTime.of(15, 0), null));

    assertThat(respuesta).contains("ya quedaste agendado");
    verify(herramientas, never()).reservar(any(), any(), any(), any());
  }

  private static final List<MensajeChat> PREGUNTO_SI_CANCELA =
      List.of(
          new MensajeChat(Autor.CLIENTE, "cancela la de mañana"),
          new MensajeChat(
              Autor.ASISTENTE,
              "¿Confirmas que cancelo tu reserva del miércoles 2 de diciembre a las 3:00 p.m."
                  + " (Lavado de moto)? Responde sí o no."));

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {"listo, gracias", "ok gracias", "dale, muchas gracias", "está bien, gracias"})
  void aceptarConGraciasUnaPreguntaPendienteNoEsCortesia(String mensaje) {
    assertThat(interprete.cortesia(mensaje, PREGUNTO_SI_CANCELA)).isEmpty();
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {"gracias", "muchas gracias, muy amable"})
  void soloGraciasEsCortesiaAunqueHayaUnaPreguntaPendiente(String mensaje) {
    List<MensajeChat> dioElPrecio =
        List.of(
            new MensajeChat(
                Autor.ASISTENTE, "Lavado de moto cuesta $15.000. ¿Para qué día te gustaría?"));

    assertThat(interprete.cortesia(mensaje, dioElPrecio)).contains(Intencion.de(Accion.GRACIAS));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "¿Qué me recomiendas?",
        "cuál es la diferencia entre el básico y el de moto",
        "¿cuál me conviene más?",
        "cuál es mejor para un carro muy sucio"
      })
  void pedirUnaRecomendacionEsConsejo(String mensaje) {
    assertThat(interprete.interpretar(mensaje, List.of()).accion()).isEqualTo(Accion.CONSEJO);
  }

  @Test
  void recomendarUnHorarioConDiaNoEsConsejo() {
    assertThat(
            interprete
                .interpretar("recomiéndame un horario mañana para el básico", List.of())
                .accion())
        .isNotEqualTo(Accion.CONSEJO);
  }
}
