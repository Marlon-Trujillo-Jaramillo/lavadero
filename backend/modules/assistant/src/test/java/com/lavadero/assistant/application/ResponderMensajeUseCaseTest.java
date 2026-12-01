package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.LlamadaHerramienta;
import com.lavadero.assistant.application.port.ModeloConversacional;
import com.lavadero.assistant.application.port.PasoModelo;
import com.lavadero.assistant.application.port.TurnoModelo;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.application.usecase.MotorReglas;
import com.lavadero.assistant.application.usecase.ResponderMensajeUseCase;
import com.lavadero.scheduling.application.usecase.ObtenerFichaClienteUseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
  private final MotorReglas motor = mock(MotorReglas.class);
  private final ObtenerFichaClienteUseCase ficha = mock(ObtenerFichaClienteUseCase.class);
  private final ResponderMensajeUseCase useCase =
      new ResponderMensajeUseCase(
          modelo,
          cuota,
          herramientas,
          motor,
          ficha,
          Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneOffset.UTC));

  @BeforeEach
  void setUp() {
    TenantContext.set(UUID.randomUUID());
    when(cuota.consumir(any())).thenReturn(true);
    when(motor.responder(any(), anyList(), any())).thenReturn("respuesta de reglas");
  }

  @AfterEach
  void tearDown() {
    TenantContext.clear();
  }

  @Test
  void elModeloUsaUnaHerramientaYLuegoResponde() {
    LlamadaHerramienta verServicios = new LlamadaHerramienta("c1", "ver_servicios", Map.of());
    List<List<TurnoModelo>> vistas = new ArrayList<>();
    when(modelo.siguientePaso(anyList(), anyList()))
        .thenAnswer(
            inv -> {
              vistas.add(List.copyOf(inv.getArgument(0)));
              return vistas.size() == 1
                  ? Optional.of(new PasoModelo(null, List.of(verServicios)))
                  : Optional.of(new PasoModelo("El básico vale $25.000", List.of()));
            });
    when(herramientas.ejecutar(CLIENTE, verServicios)).thenReturn("SERVICIOS: ...");

    RespuestaAsistenteDto respuesta = useCase.execute(comando("precios?", false));

    assertThat(respuesta.motor()).isEqualTo("ia");
    assertThat(respuesta.texto()).isEqualTo("El básico vale $25.000");
    assertThat(vistas.get(1))
        .last()
        .isEqualTo(new TurnoModelo.ResultadoHerramienta("c1", "SERVICIOS: ..."));
  }

  @Test
  void sinModeloDisponibleRespondeElMotorDeReglas() {
    when(modelo.siguientePaso(anyList(), anyList())).thenReturn(Optional.empty());

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola", false));

    assertThat(respuesta).isEqualTo(new RespuestaAsistenteDto("respuesta de reglas", "reglas"));
  }

  @Test
  void sinCuotaNiSiquieraLlamaAlModelo() {
    when(cuota.consumir(any())).thenReturn(false);

    RespuestaAsistenteDto respuesta = useCase.execute(comando("hola", false));

    assertThat(respuesta.motor()).isEqualTo("reglas");
    verify(modelo, never()).siguientePaso(anyList(), anyList());
  }

  @Test
  void siElModeloNoTerminaEnCincoPasosCaeAlMotorDeReglas() {
    LlamadaHerramienta otraVez = new LlamadaHerramienta("x", "mis_reservas", Map.of());
    when(modelo.siguientePaso(anyList(), anyList()))
        .thenReturn(Optional.of(new PasoModelo(null, List.of(otraVez))));
    when(herramientas.ejecutar(eq(CLIENTE), any())).thenReturn("nada");

    assertThat(useCase.execute(comando("hola", false)).motor()).isEqualTo("reglas");
  }

  @Test
  void elSimuladorRechazaUnIdQueNoEsCliente() {
    when(ficha.execute(any())).thenThrow(NotFoundException.de("Cliente", CLIENTE));

    assertThatThrownBy(() -> useCase.execute(comando("hola", true)))
        .isInstanceOf(NotFoundException.class);
    verify(modelo, never()).siguientePaso(anyList(), anyList());
  }

  private static ResponderMensajeCommand comando(String mensaje, boolean simulado) {
    return new ResponderMensajeCommand(CLIENTE, List.of(), mensaje, simulado);
  }
}
