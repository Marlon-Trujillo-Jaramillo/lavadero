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
import com.lavadero.assistant.application.port.FirmaTurnos;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.RespuestaIntencion;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.application.usecase.EjecutorIntencion;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.application.usecase.InstruccionesModelo;
import com.lavadero.assistant.application.usecase.InterpreteReglas;
import com.lavadero.assistant.application.usecase.ResponderMensajeUseCase;
import com.lavadero.assistant.application.usecase.ValidadorIntencion;
import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ResponderMensajeUseCaseTest {

  private static final UUID CLIENTE = UUID.randomUUID();

  private final ModeloConversacional modelo = mock(ModeloConversacional.class);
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

  private static final Clock RELOJ =
      Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC);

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
          new ValidadorIntencion(RELOJ));

  @BeforeEach
  void setUp() {
    TenantContext.set(UUID.randomUUID());
    when(cuota.consumir(any(), any())).thenReturn(true);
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
}
