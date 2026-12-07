package com.lavadero.assistant.application.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Decide la intención o el paso de cancelación mediante el grafo externo; vacío = no disponible.
 * {@code reservas}: el inicio de cada reserva próxima, en orden; solo se consulta si se llama al
 * grafo.
 */
public interface GrafoAsistente {

  Optional<DecisionGrafo> decidir(
      String threadId,
      List<TurnoModelo> conversacion,
      List<String> servicios,
      Supplier<List<LocalDateTime>> reservas,
      LocalDateTime ahora);
}
