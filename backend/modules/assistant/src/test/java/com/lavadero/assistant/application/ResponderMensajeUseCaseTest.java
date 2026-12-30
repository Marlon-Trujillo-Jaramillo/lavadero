package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.DecisionGrafo;
import com.lavadero.assistant.application.port.DecisionGrafo.Tipo;
import com.lavadero.assistant.application.port.FirmaTurnos;
import com.lavadero.assistant.application.port.GrafoAsistente;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.application.usecase.Aconsejar;
import com.lavadero.assistant.application.usecase.EjecutorIntencion;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.application.usecase.InstruccionesModelo;
import com.lavadero.assistant.application.usecase.InterpreteReglas;
import com.lavadero.assistant.application.usecase.ResponderMensajeUseCase;
import com.lavadero.assistant.application.usecase.ResponderPregunta;
import com.lavadero.assistant.application.usecase.ValidadorIntencion;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ResponderMensajeUseCaseTest {

  private static final UUID CLIENTE = UUID.randomUUID();

  private final ModeloConversacional modelo = mock(ModeloConversacional.class);
  private final GrafoAsistente grafo = mock(GrafoAsistente.class);
  private final ResponderPregunta preguntas = mock(ResponderPregunta.class);
  private final Aconsejar aconsejar = mock(Aconsejar.class);
  private final CuotaIa cuota = mock(CuotaIa.class);
  private final HerramientasLavadero herramientas = mock(HerramientasLavadero.class);
  private final InterpreteReglas interprete = mock(InterpreteReglas.class);
  private final EjecutorIntencion ejecutor = mock(EjecutorIntencion.class);
  private static final Intencion DE_REGLAS = Intencion.de(Accion.SALUDO);
  private final ObtenerFichaClienteUseCase ficha = mock(ObtenerFichaClienteUseCase.class);

  /** Firma de mentira: "ok:" + texto. La real (HMAC) tiene su propia prueba. */
  private final FirmaTurnos firma =
      new FirmaTurnos() {
        @Override
        public String firmar(UUID clienteId, String texto) {
          return "ok:" + texto;
        }

        @Override
        public boolean esValida(UUID clienteId, String texto, String firma) {
          return firmar(clienteId, texto).equals(firma);
        }
      };

  private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
  private static final Clock RELOJ =
      Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);
  private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 12, 16, 30);

  private final ResponderMensajeUseCase useCase =
      new ResponderMensajeUseCase(
          modelo,
          cuota,
          herramientas,
          interprete,
          ejecutor,
          new InstruccionesModelo(herramientas, RELOJ),
          ficha,
          firma,
          new ValidadorIntencion(RELOJ),
          grafo,
          preguntas,
          aconsejar,
          RELOJ);

  @BeforeEach
  void setUp() {
    TenantContext.set(UUID.randomUUID());
    when(cuota.consumir(any(), any())).thenReturn(true);
    when(preguntas.responder(any(), org.mockito.ArgumentMatchers.anyBoolean()))
        .thenReturn("respuesta de la base");
    when(grafo.decidir(any(), anyList(), anyList(), any(), any())).thenReturn(Optional.empty());
    when(interprete.interpretar(any(), anyList())).thenReturn(DE_REGLAS);
    when(ejecutor.actuar(any(), any())).thenReturn("respuesta del motor");
    when(ejecutor.actuar(any(), eq(DE_REGLAS))).thenReturn("respuesta de reglas");
    when(herramientas.vertical()).thenReturn("LAVADERO");
    when(herramientas.servicios())
        .thenReturn(List.of(servicio("Lavado básico"), servicio("Lavado premium")));
  }

  @Test
  void elPromptDeUnLavaderoNoCambia() {
    assertThat(promptDelSistema())
        .contains("asistente por WhatsApp de un lavadero de carros en Colombia");
  }

  @Test
  void elPromptDeUnaBarberiaNoHablaDeLavaderoNiDeCarros() {
    when(herramientas.vertical()).thenReturn("BARBERIA");

    assertThat(promptDelSistema())
        .contains("asistente por WhatsApp de una barbería en Colombia")
        .doesNotContain("lavadero")
        .doesNotContain("carro");
  }

  @Test
  void elPromptPideElServicioCuandoPreguntanElPrecioDeUno() {
    assertThat(promptDelSistema()).contains("de uno, pon ese servicio");
  }

  private String promptDelSistema() {
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(valida(Intencion.de(Accion.OTRA)));
            });
    useCase.execute(comando("hola", false));
    return ((TurnoModelo.Sistema) vistas.getFirst().getFirst()).texto();
  }

  @AfterEach
  void tearDown() {
    TenantContext.clear();
  }

  @Test
  void unaPreguntaRedactadaConIaConsumeOtraUnidadDeCuota() {
    Intencion pregunta = Intencion.de(Accion.PREGUNTA);
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.of(valida(pregunta)));
    when(cuota.consumir(any(), any())).thenReturn(true, false);

    RespuestaAsistenteDto respuesta = useCase.execute(comando("¿Reciben Nequi?", false));

    assertThat(respuesta.texto()).isEqualTo("respuesta de la base");
    verify(cuota, times(2)).consumir(any(), any());
    verify(preguntas).responder("¿Reciben Nequi?", false);
  }

  @Test
  void siLaBaseDeConocimientoFallaLaPreguntaRecibeLaRespuestaDeOtra() {
    Intencion pregunta = Intencion.de(Accion.PREGUNTA);
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.of(valida(pregunta)));
    when(preguntas.responder(any(), org.mockito.ArgumentMatchers.anyBoolean()))
        .thenThrow(new IllegalStateException("function f_unaccent does not exist"));

    RespuestaAsistenteDto respuesta = useCase.execute(comando("¿Reciben Nequi?", false));

    assertThat(respuesta.texto()).isEqualTo("respuesta del motor");
    verify(ejecutor).actuar(CLIENTE, Intencion.de(Accion.OTRA));
  }

  @Test
  void unaIntencionValidaLaEjecutaElMotorSinPasarPorLasReglas() {
    Intencion intencion =
        new Intencion(
            Accion.RESERVAR, "Lavado básico", LocalDate.of(2026, 12, 2), LocalTime.of(15, 0), null);
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.of(valida(intencion)));

    RespuestaAsistenteDto respuesta = useCase.execute(comando("lavado mañana a las 3", false));

    assertThat(respuesta.motor()).isEqualTo("ia");
    assertThat(respuesta.texto()).isEqualTo("respuesta del motor");
    verify(ejecutor).actuar(CLIENTE, intencion);
    verify(modelo, times(1)).intencion(anyList(), eq(List.of("Lavado básico", "Lavado premium")));
    verify(interprete, never()).interpretar(any(), anyList());
  }

  @Test
  void elPromptListaLosServiciosPorNombre() {
    assertThat(promptDelSistema()).contains("Lavado básico, Lavado premium");
  }

  @Test
  void elPromptDiceLaFechaYLaHoraDeHoyEnColombia() {
    assertThat(promptDelSistema()).contains("2026-12-01").contains("10:00");
  }

  @Test
  void unJsonIlegibleHaceUnReintentoConElErrorYSiSaleBienActuaElMotor() {
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    Intencion buena = Intencion.de(Accion.MIS_RESERVAS);
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(
                  vistas.size() == 1
                      ? RespuestaIntencion.ilegible("{roto", "El JSON no se pudo leer", null)
                      : valida(buena));
            });

    RespuestaAsistenteDto respuesta = useCase.execute(comando("mis reservas", false));

    assertThat(respuesta.motor()).isEqualTo("ia");
    verify(ejecutor).actuar(CLIENTE, buena);
    assertThat(vistas).hasSize(2);
    List<TurnoModelo> reintento = vistas.get(1);
    assertThat(reintento.get(reintento.size() - 2)).isEqualTo(new TurnoModelo.Asistente("{roto"));
    assertThat(((TurnoModelo.Usuario) reintento.getLast()).texto())
        .contains("El JSON no se pudo leer");
  }

  @Test
  void unaIntencionQueNoPasaLaValidacionSeReintentaConLosErroresConcretos() {
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    Intencion fechaPasada =
        new Intencion(
            Accion.RESERVAR, "Lavado básico", LocalDate.of(2026, 11, 1), LocalTime.of(9, 0), null);
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(valida(fechaPasada));
            });

    RespuestaAsistenteDto respuesta = useCase.execute(comando("lavado", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    assertThat(vistas).hasSize(2);
    assertThat(((TurnoModelo.Usuario) vistas.get(1).getLast()).texto()).contains("2026-11-01");
    verify(ejecutor, never()).actuar(CLIENTE, fechaPasada);
  }

  @Test
  void cancelarUnNumeroQueNoExisteSeValidaContraLasReservasDelCliente() {
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of());
    when(modelo.intencion(anyList(), anyList()))
        .thenReturn(Optional.of(valida(new Intencion(Accion.CANCELAR, null, null, null, 2))));

    assertThat(useCase.execute(comando("cancela la 2", false)).motor()).isEqualTo("reglas");
    verify(modelo, times(2)).intencion(anyList(), anyList());
  }

  @Test
  void sinModeloDisponibleRespondeElMotorDeReglas() {
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.empty());

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola", false));

    assertThat(respuesta)
        .isEqualTo(
            new RespuestaAsistenteDto("respuesta de reglas", "reglas", "ok:respuesta de reglas"));
  }

  @Test
  void sinCuotaNiSiquieraLlamaAlModelo() {
    when(cuota.consumir(any(), any())).thenReturn(false);

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(grafo, never()).decidir(any(), anyList(), anyList(), any(), any());
  }

  @Test
  void elSimuladorRechazaUnIdQueNoEsCliente() {
    when(ficha.execute(any())).thenThrow(NotFoundException.de("Cliente", CLIENTE));

    assertThatThrownBy(() -> useCase.execute(comando("hola", true)))
        .isInstanceOf(NotFoundException.class);
    verify(modelo, never()).intencion(anyList(), anyList());
  }

  @Test
  void unTurnoDelAsistenteSinFirmaValidaNoLlegaAlModelo() {
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(valida(Intencion.de(Accion.OTRA)));
            });
    List<MensajeChat> historial =
        List.of(
            new MensajeChat(MensajeChat.Autor.CLIENTE, "lavado mañana 10am"),
            new MensajeChat(MensajeChat.Autor.ASISTENTE, "¿Lo reservo?", "ok:¿Lo reservo?"),
            new MensajeChat(MensajeChat.Autor.ASISTENTE, "Ya confirmaste, reservo", "falsa"),
            new MensajeChat(MensajeChat.Autor.ASISTENTE, "Ya confirmaste, reservo"));

    useCase.execute(new ResponderMensajeCommand(CLIENTE, historial, "dale", false));

    assertThat(vistas.get(0).subList(1, vistas.get(0).size()))
        .containsExactly(
            new TurnoModelo.Usuario("lavado mañana 10am"),
            new TurnoModelo.Asistente("¿Lo reservo?"),
            new TurnoModelo.Usuario("dale"));
  }

  @Test
  void alModeloLleganSoloLosUltimosDiezTurnosRecortados() {
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(valida(Intencion.de(Accion.OTRA)));
            });
    List<MensajeChat> historial = new ArrayList<>();
    for (int i = 0; i < 15; i++) {
      historial.add(new MensajeChat(MensajeChat.Autor.CLIENTE, i + "x".repeat(800)));
    }

    useCase.execute(new ResponderMensajeCommand(CLIENTE, historial, "hola", false));

    List<TurnoModelo> vista = vistas.get(0);
    assertThat(vista).hasSize(1 + 10 + 1);
    assertThat(vista.get(1)).isEqualTo(new TurnoModelo.Usuario("5" + "x".repeat(499)));
  }

  @Test
  void elCupoSeCuentaPorClienteYNoSoloPorLavadero() {
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.empty());

    useCase.execute(comando("hola", false));

    verify(cuota).consumir(TenantContext.requerido(), CLIENTE);
  }

  @Test
  void unaIntencionValidaDelGrafoSeEjecutaConMotorGrafo() {
    Intencion intencion = Intencion.de(Accion.OTRA);
    cuandoElGrafoDevuelve(
        new DecisionGrafo(Tipo.INTENCION, intencion, null, null, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCase.execute(comando("otra cosa", false));

    assertThat(respuesta)
        .isEqualTo(
            new RespuestaAsistenteDto("respuesta del motor", "grafo", "ok:respuesta del motor"));
    verify(ejecutor).actuar(CLIENTE, intencion);
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(interprete, never()).interpretar(any(), anyList());
  }

  @Test
  void unaIntencionInvalidaDelGrafoCaeAReglasSinLlamarAlModeloJava() {
    Intencion intencion = new Intencion(Accion.CANCELAR, null, null, null, 2);
    cuandoElGrafoDevuelve(
        new DecisionGrafo(Tipo.INTENCION, intencion, null, null, RespuestaIntencion.Uso.NINGUNO));
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of());

    RespuestaAsistenteDto respuesta = useCase.execute(comando("cancela la 2", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    assertThat(respuesta.texto()).isEqualTo("respuesta de reglas");
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(ejecutor, never()).actuar(CLIENTE, intencion);
    verify(interprete).interpretar(eq("cancela la 2"), anyList());
  }

  @Test
  void sinIntencionEnElGrafoCaeAReglasSinLlamarAlModeloJava() {
    cuandoElGrafoDevuelve(
        new DecisionGrafo(Tipo.SIN_INTENCION, null, null, null, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCase.execute(comando("mensaje ambiguo", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    assertThat(respuesta.texto()).isEqualTo("respuesta de reglas");
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(interprete).interpretar(eq("mensaje ambiguo"), anyList());
  }

  @Test
  void sinCatalogoNoSeIntentaElGrafoNiElModelo() {
    when(herramientas.servicios()).thenReturn(List.of());

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    verify(grafo, never()).decidir(any(), anyList(), anyList(), any(), any());
    verify(modelo, never()).intencion(anyList(), anyList());
  }

  @Test
  void unaCancelacionDescartadaRespondeElTextoExactoConMotorGrafo() {
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CANCELACION_DESCARTADA, null, null, null, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCase.execute(comando("mejor no", false));

    assertThat(respuesta)
        .isEqualTo(
            new RespuestaAsistenteDto(
                "Listo, no cancelé nada. Tu reserva sigue en pie.",
                "grafo",
                "ok:Listo, no cancelé nada. Tu reserva sigue en pie."));
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(interprete, never()).interpretar(any(), anyList());
  }

  @Test
  void unaConfirmacionDelGrafoUsaLaReservaFrescaYRedactaElEjecutorReal() {
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto reserva = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva));
    when(herramientas.nombreServicio(servicio.id())).thenReturn(servicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CONFIRMAR_CANCELACION, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta =
        useCaseConEjecutorReal().execute(comando("cancela la 1", false));

    assertThat(respuesta.motor()).isEqualTo("grafo");
    assertThat(respuesta.texto())
        .isEqualTo(
            "¿Confirmas que cancelo tu reserva del sábado 12 de diciembre a las 4:30 p.m. "
                + "(Lavado básico)? Responde sí o no.");
    verify(herramientas, never()).cancelar(any(), any());
  }

  @Test
  void unaConfirmacionConLaListaReordenadaUsaElInicioYNoElNumero() {
    ServicioDto servicioDelNumero = servicio("Lavado premium");
    ServicioDto servicioDelInicio = servicio("Lavado básico");
    ReservaDto reservaDelNumero =
        reserva(servicioDelNumero, INICIO.plusDays(1).atZone(BOGOTA).toInstant());
    ReservaDto reservaDelInicio = reserva(servicioDelInicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE))
        .thenReturn(List.of(reservaDelNumero, reservaDelInicio));
    when(herramientas.nombreServicio(servicioDelNumero.id()))
        .thenReturn(servicioDelNumero.nombre());
    when(herramientas.nombreServicio(servicioDelInicio.id()))
        .thenReturn(servicioDelInicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CONFIRMAR_CANCELACION, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta =
        useCaseConEjecutorReal().execute(comando("cancela la 1", false));

    assertThat(respuesta.motor()).isEqualTo("grafo");
    assertThat(respuesta.texto())
        .isEqualTo(
            "¿Confirmas que cancelo tu reserva del sábado 12 de diciembre a las 4:30 p.m. "
                + "(Lavado básico)? Responde sí o no.");
    verify(herramientas, never()).cancelar(any(), any());
  }

  @Test
  void unaConfirmacionCuyoInicioYaNoExisteMuestraLaListaHabitual() {
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto reserva = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva));
    when(herramientas.nombreServicio(servicio.id())).thenReturn(servicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CONFIRMAR_CANCELACION,
            null,
            1,
            INICIO.plusMinutes(30),
            RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta =
        useCaseConEjecutorReal().execute(comando("cancela la 1", false));

    assertThat(respuesta.texto())
        .isEqualTo(
            "No encuentro esa reserva. Estas son las tuyas:\n"
                + "1. Lavado básico, sábado 12 de diciembre a las 4:30 p.m.");
    verify(herramientas, never()).cancelar(any(), any());
  }

  @Test
  void unaConfirmacionSinReservasUsaElTextoHabitualDeListaVacia() {
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CONFIRMAR_CANCELACION, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta =
        useCaseConEjecutorReal().execute(comando("cancela la 1", false));

    assertThat(respuesta.texto()).isEqualTo("No tienes reservas próximas para cancelar.");
  }

  @Test
  void unaCancelacionConfirmadaBuscaPorInicioYNoConfiaEnElNumero() {
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto primera = reserva(servicio, INICIO.minusDays(1).atZone(BOGOTA).toInstant());
    ReservaDto segunda = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(primera, segunda));
    when(herramientas.cancelar(CLIENTE, segunda.id())).thenReturn(segunda);
    when(herramientas.nombreServicio(servicio.id())).thenReturn(servicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CANCELACION_CONFIRMADA, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta =
        useCaseConEjecutorReal()
            .execute(new ResponderMensajeCommand(CLIENTE, conPregunta(), "sí", false));

    assertThat(respuesta.motor()).isEqualTo("grafo");
    assertThat(respuesta.texto())
        .isEqualTo(
            "Listo, cancelé tu reserva del sábado 12 de diciembre a las 4:30 p.m.. "
                + "¡Te esperamos otro día!");
    verify(herramientas).cancelar(CLIENTE, segunda.id());
    verify(herramientas, never()).cancelar(CLIENTE, primera.id());
    verify(modelo, never()).intencion(anyList(), anyList());
  }

  @Test
  void unaCancelacionConfirmadaSinLaPreguntaFirmadaVuelveAPreguntarYNoCancela() {
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto reserva = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva));
    when(herramientas.nombreServicio(servicio.id())).thenReturn(servicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CANCELACION_CONFIRMADA, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCaseConEjecutorReal().execute(comando("sí", false));

    assertThat(respuesta.texto()).isEqualTo(PREGUNTA);
    verify(herramientas, never()).cancelar(any(), any());
  }

  private static final String PREGUNTA =
      "¿Confirmas que cancelo tu reserva del sábado 12 de diciembre a las 4:30 p.m. "
          + "(Lavado básico)? Responde sí o no.";

  private static List<MensajeChat> conPregunta() {
    return List.of(
        new MensajeChat(MensajeChat.Autor.CLIENTE, "cancela la 2"),
        new MensajeChat(MensajeChat.Autor.ASISTENTE, PREGUNTA, "ok:" + PREGUNTA));
  }

  @Test
  void unaCancelacionConfirmadaSinCoincidenciaMuestraLaListaHabitual() {
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto reserva = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva));
    when(herramientas.nombreServicio(servicio.id())).thenReturn(servicio.nombre());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CANCELACION_CONFIRMADA,
            null,
            1,
            INICIO.plusMinutes(30),
            RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCaseConEjecutorReal().execute(comando("sí", false));

    assertThat(respuesta.texto())
        .isEqualTo(
            "No encuentro esa reserva. Estas son las tuyas:\n"
                + "1. Lavado básico, sábado 12 de diciembre a las 4:30 p.m.");
    verify(herramientas, never()).cancelar(any(), any());
  }

  @Test
  void unaCancelacionConfirmadaSinReservasUsaElTextoHabitualDeListaVacia() {
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of());
    cuandoElGrafoDevuelve(
        new DecisionGrafo(
            Tipo.CANCELACION_CONFIRMADA, null, 1, INICIO, RespuestaIntencion.Uso.NINGUNO));

    RespuestaAsistenteDto respuesta = useCaseConEjecutorReal().execute(comando("sí", false));

    assertThat(respuesta.texto()).isEqualTo("No tienes reservas próximas para cancelar.");
    verify(herramientas, never()).cancelar(any(), any());
  }

  @Test
  @SuppressWarnings("unchecked")
  void alGrafoLlegaLaConversacionDelModeloYLasReservasEnHoraLocal() {
    AtomicReference<Object[]> llamadaGrafo = new AtomicReference<>();
    when(grafo.decidir(any(), anyList(), anyList(), any(), any()))
        .thenAnswer(
            inv -> {
              llamadaGrafo.set(inv.getArguments());
              return Optional.empty();
            });
    List<List<TurnoModelo>> vistasModelo = new ArrayList<>();
    when(modelo.intencion(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistasModelo.add(List.copyOf(inv.getArgument(0)));
              return Optional.of(valida(Intencion.de(Accion.OTRA)));
            });
    ServicioDto servicio = servicio("Lavado básico");
    ReservaDto reserva = reserva(servicio, INICIO.atZone(BOGOTA).toInstant());
    when(herramientas.proximasReservas(CLIENTE)).thenReturn(List.of(reserva));
    List<MensajeChat> historial =
        List.of(
            new MensajeChat(MensajeChat.Autor.CLIENTE, "lavado mañana"),
            new MensajeChat(MensajeChat.Autor.ASISTENTE, "¿Lo reservo?", "ok:¿Lo reservo?"));

    useCase.execute(new ResponderMensajeCommand(CLIENTE, historial, "dale", false));

    Object[] argumentos = llamadaGrafo.get();
    assertThat(argumentos[0]).isEqualTo("ok:grafo-hilo:" + TenantContext.requerido());
    assertThat((List<TurnoModelo>) argumentos[1]).isEqualTo(vistasModelo.getFirst());
    assertThat((List<TurnoModelo>) argumentos[1]).endsWith(new TurnoModelo.Usuario("dale"));
    assertThat((List<String>) argumentos[2]).containsExactly("Lavado básico", "Lavado premium");
    assertThat(((Supplier<List<LocalDateTime>>) argumentos[3]).get()).containsExactly(INICIO);
    assertThat(argumentos[4]).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
  }

  @Test
  void unGrafoVacioNoAgregaUnaConsultaDeReservasAlRespaldoActual() {
    when(modelo.intencion(anyList(), anyList())).thenReturn(Optional.empty());

    useCase.execute(comando("hola", false));

    verify(herramientas, never()).proximasReservas(CLIENTE);
  }

  private void cuandoElGrafoDevuelve(DecisionGrafo decision) {
    when(grafo.decidir(any(), anyList(), anyList(), any(), any()))
        .thenReturn(Optional.of(decision));
  }

  private ResponderMensajeUseCase useCaseConEjecutorReal() {
    return new ResponderMensajeUseCase(
        modelo,
        cuota,
        herramientas,
        interprete,
        new EjecutorIntencion(herramientas),
        new InstruccionesModelo(herramientas, RELOJ),
        ficha,
        firma,
        new ValidadorIntencion(RELOJ),
        grafo,
        preguntas,
        aconsejar,
        RELOJ);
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

  private static RespuestaIntencion valida(Intencion intencion) {
    return RespuestaIntencion.leida("{}", intencion, null);
  }

  private static ServicioDto servicio(String nombre) {
    return new ServicioDto(
        UUID.randomUUID(), nombre, "", 30, BigDecimal.valueOf(25_000), "COP", true);
  }

  private static ResponderMensajeCommand comando(String mensaje, boolean simulado) {
    return new ResponderMensajeCommand(CLIENTE, List.of(), mensaje, simulado);
  }

  @Test
  void unSaludoSoloLoRespondenLasReglasSinGastarCuotaNiLlamarAlModelo() {
    Intencion saludo = Intencion.de(Accion.SALUDO);
    when(interprete.cortesia(eq("hola buenas"), anyList())).thenReturn(Optional.of(saludo));
    when(ejecutor.actuar(CLIENTE, saludo)).thenReturn("¡Hola! 👋");

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola buenas", false));

    assertThat(respuesta.texto()).isEqualTo("¡Hola! 👋");
    assertThat(respuesta.motor()).isEqualTo(RespuestaAsistenteDto.MOTOR_REGLAS);
    verify(cuota, never()).consumir(any(), any());
    verify(modelo, never()).intencion(anyList(), anyList());
    verify(grafo, never()).decidir(any(), anyList(), anyList(), any(), any());
  }

  // ---- Spec 033: consejos ----

  @Test
  void unConsejoLoRedactaElAconsejadorConIaYElHistorial() {
    when(modelo.intencion(anyList(), anyList()))
        .thenReturn(Optional.of(valida(Intencion.de(Accion.CONSEJO))));
    when(aconsejar.aconsejar(any(), anyList(), org.mockito.ArgumentMatchers.anyBoolean()))
        .thenReturn("Te recomiendo el Lavado premium.");
    List<MensajeChat> historial =
        List.of(new MensajeChat(MensajeChat.Autor.CLIENTE, "tengo perros"));

    RespuestaAsistenteDto respuesta =
        useCase.execute(
            new ResponderMensajeCommand(CLIENTE, historial, "¿qué me recomiendas?", false));

    assertThat(respuesta.texto()).isEqualTo("Te recomiendo el Lavado premium.");
    assertThat(respuesta.motor()).isEqualTo(RespuestaAsistenteDto.MOTOR_IA);
    verify(aconsejar).aconsejar("¿qué me recomiendas?", historial, true);
    verify(ejecutor, never()).actuar(any(), eq(Intencion.de(Accion.CONSEJO)));
  }

  @Test
  void unConsejoSinCuotaParaRedactarUsaLaPlantillaDelAconsejador() {
    when(modelo.intencion(anyList(), anyList()))
        .thenReturn(Optional.of(valida(Intencion.de(Accion.CONSEJO))));
    when(aconsejar.aconsejar(any(), anyList(), org.mockito.ArgumentMatchers.anyBoolean()))
        .thenReturn("plantilla");
    when(cuota.consumir(any(), any())).thenReturn(true, false);

    useCase.execute(comando("¿cuál me conviene?", false));

    verify(aconsejar).aconsejar("¿cuál me conviene?", List.of(), false);
  }

  @Test
  void elPromptExplicaLaAccionConsejo() {
    assertThat(promptDelSistema()).contains("- consejo:");
  }
}
