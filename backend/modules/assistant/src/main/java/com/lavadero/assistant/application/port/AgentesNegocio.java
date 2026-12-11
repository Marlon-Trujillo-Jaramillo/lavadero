package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FotoNegocio;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Supervisor y trabajadores por área (servicio de IA); vacío = no disponible, se usan reglas. */
public interface AgentesNegocio {

  Optional<RutaNegocio> ruta(String pregunta);

  Optional<Respuestas> responder(
      String pregunta, FotoNegocio foto, Set<AreaNegocio> areas, LocalDateTime ahora);

  record Respuestas(List<RespuestaArea> respuestas, UsoNegocio uso) {}
}
