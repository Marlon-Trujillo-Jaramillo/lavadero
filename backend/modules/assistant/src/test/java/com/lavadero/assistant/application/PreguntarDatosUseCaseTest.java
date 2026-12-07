package com.lavadero.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.assistant.application.command.PreguntarDatosCommand;
import com.lavadero.assistant.application.dto.RespuestaDatosDto;
import com.lavadero.assistant.application.dto.ResultadoConsulta;
import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.EjecutorConsultasDatos;
import com.lavadero.assistant.application.port.TraductorPreguntasSql;
import com.lavadero.assistant.application.port.TraductorPreguntasSql.ContextoNegocio;
import com.lavadero.assistant.application.port.TraductorPreguntasSql.Traduccion;
import com.lavadero.assistant.application.port.ValidadorConsultas;
import com.lavadero.assistant.application.usecase.PreguntarDatosUseCase;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import com.lavadero.shared.security.TenantContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PreguntarDatosUseCaseTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID USUARIO = UUID.randomUUID();
  private static final UUID NORTE = UUID.randomUUID();
  private static final String SQL = "select sum(precio) from ia_ventas";
  private static final ResultadoConsulta RESULTADO =
      new ResultadoConsulta(List.of("total"), List.of("decimal"), List.of(List.of(1000)), false);

  private final CuotaIa cuota = mock(CuotaIa.class);
  private final TraductorPreguntasSql traductor = mock(TraductorPreguntasSql.class);
  private final ValidadorConsultas validador = mock(ValidadorConsultas.class);
  private final EjecutorConsultasDatos ejecutor = mock(EjecutorConsultasDatos.class);
  private final BuscarServiciosActivosUseCase servicios = mock(BuscarServiciosActivosUseCase.class);
  // 2026-12-08 03:00 UTC = 2026-12-07 22:00 en Bogotá: "hoy" es el 7, no el 8.
  private final Clock reloj = Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), ZoneOffset.UTC);

  private final PreguntarDatosUseCase useCase =
      new PreguntarDatosUseCase(cuota, traductor, validador, ejecutor, servicios, reloj);

  @BeforeEach
  void negocio() {
    TenantContext.set(TENANT);
    when(cuota.consumir(TENANT, USUARIO)).thenReturn(true);
    when(servicios.execute(null)).thenReturn(List.of(servicio("Fade clásico")));
    when(validador.validar(any())).thenAnswer(i -> i.getArgument(0) + " limit 200");
  }

  @AfterEach
  void limpiar() {
    TenantContext.clear();
  }

  @Test
  void respondeConElResultadoElTituloYElSqlEjecutado() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(false, SQL, "Ventas", "")));
    when(ejecutor.ejecutar(SQL + " limit 200", null)).thenReturn(RESULTADO);

    RespuestaDatosDto r = useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    assertThat(r.tipo()).isEqualTo("resultado");
    assertThat(r.titulo()).isEqualTo("Ventas");
    assertThat(r.sql()).isEqualTo(SQL + " limit 200");
    assertThat(r.filas()).isEqualTo(RESULTADO.filas());
  }

  @Test
  void elPromptRecibeHoyEnBogotaYLosServicios() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(true, "", "", "No está")));
    useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    ArgumentCaptor<ContextoNegocio> contexto = ArgumentCaptor.forClass(ContextoNegocio.class);
    verify(traductor).traducir(eq("¿Cuánto vendí?"), contexto.capture(), anyList());
    assertThat(contexto.getValue().hoy()).isEqualTo(LocalDate.of(2026, 12, 7));
    assertThat(contexto.getValue().servicios()).containsExactly("Fade clásico");
  }

  @Test
  void elAdminDeSucursalConsultaSoloSuSucursal() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(false, SQL, "Ventas", "")));
    when(ejecutor.ejecutar(any(), eq(NORTE))).thenReturn(RESULTADO);

    PrincipalAutenticado adminNorte =
        new PrincipalAutenticado(USUARIO, TENANT, NORTE, Set.of("ADMIN_SUCURSAL"), "jti");
    useCase.execute(comando(AlcanceSucursal.de(adminNorte)));

    verify(ejecutor).ejecutar(SQL + " limit 200", NORTE);
  }

  @Test
  void sinRespuestaNoEjecutaNada() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(true, "", "", "Los teléfonos no se guardan aquí.")));

    RespuestaDatosDto r = useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    assertThat(r.tipo()).isEqualTo("sin_respuesta");
    assertThat(r.mensaje()).isEqualTo("Los teléfonos no se guardan aquí.");
    verify(validador, never()).validar(any());
    verify(ejecutor, never()).ejecutar(any(), any());
  }

  @Test
  void sinCuotaNoLlamaAlModelo() {
    when(cuota.consumir(TENANT, USUARIO)).thenReturn(false);

    RespuestaDatosDto r = useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    assertThat(r.tipo()).isEqualTo("no_disponible");
    verify(traductor, never()).traducir(any(), any(), anyList());
  }

  @Test
  void siElModeloNoRespondeNoEstaDisponible() {
    when(traductor.traducir(any(), any(), anyList())).thenReturn(Optional.empty());

    assertThat(useCase.execute(comando(AlcanceSucursal.todoElTenant())).tipo())
        .isEqualTo("no_disponible");
  }

  @Test
  void unRechazoSeLeDevuelveAlModeloYSeReintentaUnaVez() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(false, "select now()", "Ventas", "")))
        .thenReturn(Optional.of(new Traduccion(false, SQL, "Ventas", "")));
    when(validador.validar("select now()"))
        .thenThrow(ConsultaDatosRechazada.porValidador("Función no permitida: now"));
    when(ejecutor.ejecutar(SQL + " limit 200", null)).thenReturn(RESULTADO);

    RespuestaDatosDto r = useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    assertThat(r.tipo()).isEqualTo("resultado");
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<String>> errores = ArgumentCaptor.forClass(List.class);
    verify(traductor, times(2)).traducir(any(), any(), errores.capture());
    assertThat(errores.getAllValues().get(1))
        .containsExactly("Consulta no permitida: Función no permitida: now");
  }

  @Test
  void dosRechazosSeguidosTerminanEnNoPude() {
    when(traductor.traducir(any(), any(), anyList()))
        .thenReturn(Optional.of(new Traduccion(false, SQL, "Ventas", "")));
    when(ejecutor.ejecutar(any(), any()))
        .thenThrow(ConsultaDatosRechazada.porLaBase("column \"x\" does not exist"));

    RespuestaDatosDto r = useCase.execute(comando(AlcanceSucursal.todoElTenant()));

    assertThat(r.tipo()).isEqualTo("no_pude");
    assertThat(r.sql()).isNull();
    verify(traductor, times(2)).traducir(any(), any(), anyList());
  }

  private static PreguntarDatosCommand comando(AlcanceSucursal alcance) {
    return new PreguntarDatosCommand(USUARIO, alcance, "¿Cuánto vendí?");
  }

  private static ServicioDto servicio(String nombre) {
    return new ServicioDto(UUID.randomUUID(), nombre, null, 30, BigDecimal.TEN, "COP", true);
  }
}
