package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.command.PreguntarNegocioCommand;
import com.lavadero.assistant.application.dto.RespuestaNegocioDto;
import com.lavadero.assistant.application.port.AgentesNegocio;
import com.lavadero.assistant.application.port.AgentesNegocio.Respuestas;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.FotosNegocio;
import com.lavadero.assistant.application.port.RespuestaArea;
import com.lavadero.assistant.application.port.RutaNegocio;
import com.lavadero.assistant.application.port.UsoNegocio;
import com.lavadero.assistant.application.usecase.PlantillasNegocio;
import com.lavadero.assistant.application.usecase.PreguntarNegocioUseCase;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaCobro;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import com.lavadero.shared.application.exception.ForbiddenException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import com.lavadero.shared.security.TenantContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PreguntarNegocioUseCaseTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID USUARIO = UUID.randomUUID();
  private static final UsoNegocio USO_RUTA = new UsoNegocio(10, 2, 1);
  private static final UsoNegocio USO_RESP = new UsoNegocio(30, 8, 2);

  private final CuotaIa cuota = mock(CuotaIa.class);
  private final AgentesNegocio agentes = mock(AgentesNegocio.class);
  private final FotosNegocio fotos = mock(FotosNegocio.class);
  private PreguntarNegocioUseCase useCase;

  @BeforeEach
  void setUp() {
    TenantContext.set(TENANT);
    when(cuota.consumir(TENANT, USUARIO)).thenReturn(true);
    useCase =
        new PreguntarNegocioUseCase(
            cuota,
            agentes,
            fotos,
            Clock.fixed(Instant.parse("2026-12-10T15:00:30Z"), ZoneOffset.UTC));
  }

  @AfterEach
  void limpiar() {
    TenantContext.clear();
  }

  @Test
  void usaElTextoDelAgenteSiLasCifrasCuadran() {
    when(agentes.ruta("¿qué compro?"))
        .thenReturn(Optional.of(new RutaNegocio(List.of(AreaNegocio.INVENTARIO), false, USO_RUTA)));
    when(fotos.armar(any(), any())).thenReturn(foto());
    when(agentes.responder(anyString(), any(), any(), any()))
        .thenReturn(
            Optional.of(
                new Respuestas(
                    List.of(
                        new RespuestaArea(
                            AreaNegocio.INVENTARIO,
                            "Compra Talco: quedan 1 y el mínimo es 2.",
                            List.of("i1"))),
                    USO_RESP)));

    RespuestaNegocioDto r = preguntar("  ¿qué compro?  ");

    assertThat(r.texto()).isEqualTo("Compra Talco: quedan 1 y el mínimo es 2.");
    assertThat(r.motor()).isEqualTo(RespuestaNegocioDto.MOTOR_GRAFO);
    assertThat(r.areas()).containsExactly("inventario");
    assertThat(r.rechazadas()).isZero();
    assertThat(r.fueraDeAlcance()).isFalse();
    assertThat(r.uso()).isEqualTo(new UsoNegocio(40, 10, 3));
    ArgumentCaptor<LocalDateTime> ahora = ArgumentCaptor.forClass(LocalDateTime.class);
    verify(agentes).responder(anyString(), any(), any(), ahora.capture());
    assertThat(ahora.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 10, 10, 0));
  }

  @Test
  void unaCifraInventadaSeReemplazaPorLaPlantilla() {
    when(agentes.ruta(anyString()))
        .thenReturn(Optional.of(new RutaNegocio(List.of(AreaNegocio.INVENTARIO), false, USO_RUTA)));
    when(fotos.armar(any(), any())).thenReturn(foto());
    when(agentes.responder(anyString(), any(), any(), any()))
        .thenReturn(
            Optional.of(
                new Respuestas(
                    List.of(
                        new RespuestaArea(
                            AreaNegocio.INVENTARIO, "Compra Talco: quedan 77.", List.of("i1"))),
                    USO_RESP)));

    RespuestaNegocioDto r = preguntar("¿qué compro?");

    assertThat(r.texto()).isEqualTo(PlantillasNegocio.texto(AreaNegocio.INVENTARIO, foto()));
    assertThat(r.rechazadas()).isEqualTo(1);
    assertThat(r.motor()).isEqualTo(RespuestaNegocioDto.MOTOR_GRAFO);
  }

  @Test
  void sinCuotaResponderReglasSinLlamarAgentes() {
    when(cuota.consumir(TENANT, USUARIO)).thenReturn(false);
    when(fotos.armar(any(), any())).thenReturn(foto());

    RespuestaNegocioDto r = preguntar("¿qué debo comprar?");

    assertThat(r.motor()).isEqualTo(RespuestaNegocioDto.MOTOR_REGLAS);
    assertThat(r.texto()).isEqualTo(PlantillasNegocio.texto(AreaNegocio.INVENTARIO, foto()));
    verifyNoInteractions(agentes);
  }

  @Test
  void siElGrafoNoResponderUsaReglas() {
    when(agentes.ruta(anyString())).thenReturn(Optional.empty());
    when(fotos.armar(any(), any())).thenReturn(foto());

    RespuestaNegocioDto r = preguntar("¿qué debo comprar?");

    assertThat(r.motor()).isEqualTo(RespuestaNegocioDto.MOTOR_REGLAS);
    assertThat(r.areas()).containsExactly("inventario");
    verify(agentes, never()).responder(anyString(), any(), any(), any());
  }

  @Test
  void fueraDeAlcanceNoArmaFotos() {
    when(agentes.ruta(anyString()))
        .thenReturn(Optional.of(new RutaNegocio(List.of(), true, USO_RUTA)));

    RespuestaNegocioDto r = preguntar("¿cuánto vendí en octubre?");

    assertThat(r.texto()).isEqualTo(PlantillasNegocio.FUERA_DE_ALCANCE);
    assertThat(r.fueraDeAlcance()).isTrue();
    verify(fotos, never()).armar(any(), any());
  }

  @Test
  void fueraDeAlcanceConReglasTampocoArmaFotos() {
    when(cuota.consumir(TENANT, USUARIO)).thenReturn(false);

    RespuestaNegocioDto r = preguntar("cuéntame un chiste");

    assertThat(r.fueraDeAlcance()).isTrue();
    assertThat(r.motor()).isEqualTo(RespuestaNegocioDto.MOTOR_REGLAS);
    verify(fotos, never()).armar(any(), any());
  }

  @Test
  void unAreaVaciaUsaPlantillaYElModeloNoLaRecibe() {
    when(agentes.ruta(anyString()))
        .thenReturn(
            Optional.of(
                new RutaNegocio(
                    List.of(AreaNegocio.AGENDA, AreaNegocio.INVENTARIO), false, USO_RUTA)));
    when(fotos.armar(any(), any())).thenReturn(foto());
    when(agentes.responder(anyString(), any(), any(), any()))
        .thenReturn(
            Optional.of(
                new Respuestas(
                    List.of(
                        new RespuestaArea(
                            AreaNegocio.INVENTARIO,
                            "Compra Talco: quedan 1 y el mínimo es 2.",
                            List.of("i1"))),
                    USO_RESP)));

    RespuestaNegocioDto r = preguntar("agenda e insumos");

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Set<AreaNegocio>> pedidas = ArgumentCaptor.forClass(Set.class);
    verify(agentes).responder(anyString(), any(), pedidas.capture(), any());
    assertThat(pedidas.getValue()).containsExactly(AreaNegocio.INVENTARIO);
    assertThat(r.texto())
        .isEqualTo(
            "No tienes reservas para hoy ni para mañana.\n\nCompra Talco: quedan 1 y el mínimo es 2.");
  }

  @Test
  void conLosCobrosRecortadosRespondeLaPlantillaYElModeloNoLosRecibe() {
    // El modelo tomaba las 50 filas que ve como si fueran todas ("faltan 50" con 200 reales).
    var recortada =
        new FotoNegocio(
            List.of(), 0, List.of(), 0, fotoCompleta().cobros(), 200, new BigDecimal("8146000"));
    when(agentes.ruta(anyString()))
        .thenReturn(Optional.of(new RutaNegocio(List.of(AreaNegocio.COBROS), false, USO_RUTA)));
    when(fotos.armar(any(), any())).thenReturn(recortada);

    RespuestaNegocioDto r = preguntar("¿qué me falta por facturar?");

    assertThat(r.texto()).startsWith("Por facturar: 200 servicios por $8.146.000.");
    verify(agentes, never()).responder(anyString(), any(), any(), any());
  }

  @Test
  void dosAreasSalenEnElOrdenAgendaInventarioCobros() {
    when(agentes.ruta(anyString()))
        .thenReturn(
            Optional.of(
                new RutaNegocio(
                    List.of(AreaNegocio.COBROS, AreaNegocio.AGENDA, AreaNegocio.INVENTARIO),
                    false,
                    USO_RUTA)));
    when(fotos.armar(any(), any())).thenReturn(fotoCompleta());
    when(agentes.responder(anyString(), any(), any(), any())).thenReturn(Optional.empty());

    RespuestaNegocioDto r = preguntar("resumen de todo");

    assertThat(r.areas()).containsExactly("agenda", "inventario", "cobros");
    FotoNegocio f = fotoCompleta();
    assertThat(r.texto())
        .isEqualTo(
            PlantillasNegocio.texto(AreaNegocio.AGENDA, f)
                + "\n\n"
                + PlantillasNegocio.texto(AreaNegocio.INVENTARIO, f)
                + "\n\n"
                + PlantillasNegocio.texto(AreaNegocio.COBROS, f));
    assertThat(r.rechazadas()).isZero();
  }

  @Test
  void sinSucursalAsignadaRechazaAntesDeGastarCuotaOLlamarAlModelo() {
    AlcanceSucursal sinSucursal =
        AlcanceSucursal.de(
            new PrincipalAutenticado(USUARIO, TENANT, null, Set.of("ADMIN_SUCURSAL"), "jti"));

    assertThatThrownBy(
            () ->
                useCase.execute(new PreguntarNegocioCommand(USUARIO, sinSucursal, "¿qué compro?")))
        .isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(cuota, agentes, fotos);
  }

  private RespuestaNegocioDto preguntar(String pregunta) {
    return useCase.execute(
        new PreguntarNegocioCommand(USUARIO, AlcanceSucursal.todoElTenant(), pregunta));
  }

  private static FotoNegocio foto() {
    return new FotoNegocio(
        List.of(),
        0,
        List.of(
            new FilaInventario(
                "i1", "Talco", new BigDecimal("1"), new BigDecimal("2"), "kg", true)),
        1,
        List.of(),
        0,
        BigDecimal.ZERO);
  }

  private static FotoNegocio fotoCompleta() {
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
        foto().inventario(),
        1,
        List.of(new FilaCobro("c1", LocalDate.of(2026, 12, 8), "Fade", new BigDecimal("25000"))),
        1,
        new BigDecimal("25000"));
  }
}
