package com.lavadero.assistant.application.usecase;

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
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * El dueño pregunta por sus números en español y recibe una tabla (spec 030): el modelo escribe el
 * SQL, el validador lo revisa y el ejecutor lo corre como lector, en solo lectura y con el alcance
 * de sucursal de quien pregunta. Si el validador o la base rechazan la consulta, el modelo tiene un
 * reintento con el motivo.
 *
 * <p>Sin {@code @Transactional} a propósito: la llamada al modelo tarda segundos y no debe tener
 * una conexión tomada. La única transacción (de solo lectura) la abre el ejecutor.
 */
@Service
public class PreguntarDatosUseCase implements UseCase<PreguntarDatosCommand, RespuestaDatosDto> {

  static final String NO_DISPONIBLE =
      "El asistente de datos no está disponible ahora. Mientras tanto, revisa los reportes de abajo.";
  static final String NO_PUDE =
      "No pude armar esa consulta. Prueba a decirlo de otra forma, con el periodo y el servicio.";
  static final String SIN_RESPUESTA = "Ese dato no se guarda en el sistema.";

  private static final Logger LOG = LoggerFactory.getLogger(PreguntarDatosUseCase.class);
  private static final int INTENTOS = 2;

  private final CuotaIa cuota;
  private final TraductorPreguntasSql traductor;
  private final ValidadorConsultas validador;
  private final EjecutorConsultasDatos ejecutor;
  private final BuscarServiciosActivosUseCase servicios;
  private final Clock reloj;

  public PreguntarDatosUseCase(
      CuotaIa cuota,
      TraductorPreguntasSql traductor,
      ValidadorConsultas validador,
      EjecutorConsultasDatos ejecutor,
      BuscarServiciosActivosUseCase servicios,
      Clock reloj) {
    this.cuota = cuota;
    this.traductor = traductor;
    this.validador = validador;
    this.ejecutor = ejecutor;
    this.servicios = servicios;
    this.reloj = reloj;
  }

  @Override
  public RespuestaDatosDto execute(PreguntarDatosCommand comando) {
    UUID tenantId = TenantContext.get().orElseThrow(() -> new IllegalStateException("Sin negocio"));
    UUID sucursal = comando.alcance().resolverFiltro(null);
    ContextoNegocio contexto =
        new ContextoNegocio(
            LocalDate.now(reloj.withZone(FormatoAsistente.ZONA)),
            servicios.execute(null).stream().map(ServicioDto::nombre).toList());

    List<String> errores = new ArrayList<>();
    for (int intento = 1; intento <= INTENTOS; intento++) {
      // Cada llamada al modelo gasta cuota, también el reintento.
      if (!cuota.consumir(tenantId, comando.usuarioId())) {
        return intento == 1
            ? RespuestaDatosDto.sinResultado("no_disponible", NO_DISPONIBLE)
            : RespuestaDatosDto.sinResultado("no_pude", NO_PUDE);
      }
      Optional<Traduccion> traduccion = traductor.traducir(comando.pregunta(), contexto, errores);
      if (traduccion.isEmpty()) {
        return RespuestaDatosDto.sinResultado("no_disponible", NO_DISPONIBLE);
      }
      Traduccion t = traduccion.get();
      if (t.sinRespuesta()) {
        String motivo = t.motivo() == null || t.motivo().isBlank() ? SIN_RESPUESTA : t.motivo();
        return RespuestaDatosDto.sinResultado("sin_respuesta", motivo);
      }
      try {
        String sql = validador.validar(t.sql());
        ResultadoConsulta r = ejecutor.ejecutar(sql, sucursal);
        return new RespuestaDatosDto(
            "resultado", t.titulo(), r.columnas(), r.tipos(), r.filas(), sql, r.truncado(), null);
      } catch (ConsultaDatosRechazada e) {
        LOG.info(
            "Asistente de datos: consulta rechazada por {} ({}), intento {}",
            e.errorDeLaBase() ? "la base" : "el validador",
            // El motivo puede traer identificadores que escribió el modelo: sin saltos de línea.
            e.getMessage().replaceAll("[\\r\\n]", " "),
            intento);
        errores.add(
            (e.errorDeLaBase() ? "La base rechazó la consulta: " : "Consulta no permitida: ")
                + e.getMessage());
      }
    }
    return RespuestaDatosDto.sinResultado("no_pude", NO_PUDE);
  }
}
