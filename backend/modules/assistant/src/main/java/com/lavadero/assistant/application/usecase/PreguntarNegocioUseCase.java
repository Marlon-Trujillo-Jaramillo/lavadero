package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.command.PreguntarNegocioCommand;
import com.lavadero.assistant.application.dto.RespuestaNegocioDto;
import com.lavadero.assistant.application.port.AgentesNegocio;
import com.lavadero.assistant.application.port.AgentesNegocio.Respuestas;
import com.lavadero.assistant.application.port.CuotaIa;
import com.lavadero.assistant.application.port.FotosNegocio;
import com.lavadero.assistant.application.port.RespuestaArea;
import com.lavadero.assistant.application.port.RutaNegocio;
import com.lavadero.assistant.application.port.UsoNegocio;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.EnrutadorReglasNegocio;
import com.lavadero.assistant.domain.model.FotoNegocio;
import com.lavadero.assistant.domain.model.ValidadorCifrasNegocio;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * El dueño le pregunta a su negocio (spec 031): el supervisor reparte la pregunta entre agentes por
 * área y el backend revisa cada respuesta contra las filas reales antes de usarla; si no cuadra,
 * ese pedazo sale de una plantilla. Sin IA (o sin cuota) responde el enrutador de reglas.
 *
 * <p>Sin {@code @Transactional} a propósito: las llamadas al modelo tardan segundos y no deben
 * tener una conexión tomada; cada foto la arma un caso de uso de solo lectura.
 */
@Service
public class PreguntarNegocioUseCase
    implements UseCase<PreguntarNegocioCommand, RespuestaNegocioDto> {

  private static final Logger LOG = LoggerFactory.getLogger(PreguntarNegocioUseCase.class);

  private final CuotaIa cuota;
  private final AgentesNegocio agentes;
  private final FotosNegocio fotos;
  private final Clock reloj;

  public PreguntarNegocioUseCase(
      CuotaIa cuota, AgentesNegocio agentes, FotosNegocio fotos, Clock reloj) {
    this.cuota = cuota;
    this.agentes = agentes;
    this.fotos = fotos;
    this.reloj = reloj;
  }

  @Override
  public RespuestaNegocioDto execute(PreguntarNegocioCommand comando) {
    String pregunta = comando.pregunta().strip();
    // Sin sucursal asignada, 403 antes de gastar cuota o mandar la pregunta al modelo.
    comando.alcance().resolverFiltro(null);
    boolean conIa = cuota.consumir(TenantContext.requerido(), comando.usuarioId());
    Optional<RutaNegocio> ruta = conIa ? agentes.ruta(pregunta) : Optional.empty();

    List<AreaNegocio> areas;
    boolean fuera;
    String motor;
    if (ruta.isPresent()) {
      areas = ruta.get().areas();
      fuera = ruta.get().fueraDeAlcance();
      motor = RespuestaNegocioDto.MOTOR_GRAFO;
    } else {
      areas = EnrutadorReglasNegocio.areas(pregunta);
      fuera = false;
      motor = RespuestaNegocioDto.MOTOR_REGLAS;
    }
    UsoNegocio uso = ruta.map(RutaNegocio::uso).orElse(UsoNegocio.cero());

    if (areas.isEmpty() || fuera) {
      return new RespuestaNegocioDto(
          PlantillasNegocio.FUERA_DE_ALCANCE, List.of(), motor, true, 0, uso);
    }

    // Siempre en el orden del enum, sin repetidas, sin importar cómo las mande el supervisor.
    Set<AreaNegocio> pedidas = EnumSet.copyOf(areas);
    FotoNegocio foto = fotos.armar(Set.copyOf(pedidas), comando.alcance());
    List<AreaNegocio> conDatos =
        pedidas.stream()
            .filter(area -> !PlantillasNegocio.vacia(area, foto))
            // Con la lista recortada el modelo cuenta y suma solo lo que ve: responde la plantilla.
            .filter(area -> area != AreaNegocio.COBROS || !foto.cobrosRecortados())
            .toList();

    Optional<Respuestas> respuestas = Optional.empty();
    if (RespuestaNegocioDto.MOTOR_GRAFO.equals(motor) && !conDatos.isEmpty()) {
      respuestas = agentes.responder(pregunta, foto, Set.copyOf(conDatos), ahora());
      uso = uso.mas(respuestas.map(Respuestas::uso).orElse(UsoNegocio.cero()));
    }

    List<String> textos = new ArrayList<>();
    int rechazadas = 0;
    for (AreaNegocio area : pedidas) {
      Optional<RespuestaArea> r =
          respuestas.stream()
              .flatMap(x -> x.respuestas().stream())
              .filter(x -> x.area() == area)
              .findFirst();
      if (r.isPresent()) {
        List<String> errores =
            ValidadorCifrasNegocio.errores(area, r.get().texto(), r.get().citas(), foto);
        if (errores.isEmpty()) {
          textos.add(r.get().texto());
          continue;
        }
        rechazadas++;
        // Solo el conteo: los errores traen texto del modelo.
        LOG.info(
            "Asistente del negocio: respuesta de {} rechazada ({} errores)",
            area.clave(),
            errores.size());
      }
      textos.add(PlantillasNegocio.texto(area, foto));
    }
    return new RespuestaNegocioDto(
        String.join("\n\n", textos),
        pedidas.stream().map(AreaNegocio::clave).toList(),
        motor,
        false,
        rechazadas,
        uso);
  }

  private LocalDateTime ahora() {
    return LocalDateTime.now(reloj.withZone(FormatoAsistente.ZONA)).truncatedTo(ChronoUnit.MINUTES);
  }
}
