package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.Vectorizador;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.ModoBusqueda;
import com.lavadero.assistant.domain.model.OrdenesAlAsistente;
import com.lavadero.assistant.domain.model.PoliticaRelevancia;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Los fragmentos de la base del negocio que responden una pregunta (spec 029): búsqueda híbrida,
 * descarte de fragmentos que dan órdenes al asistente ({@link OrdenesAlAsistente}), filtro de
 * relevancia y los {@value #MAXIMO} mejores. Vacío = el asistente se abstiene.
 *
 * <p>Sin {@code @Transactional}: vectorizar la pregunta es una llamada HTTP; la consulta abre su
 * propia transacción (con el tenant) en el repositorio.
 */
@Service
public class BuscarConocimientoUseCase implements UseCase<String, List<FragmentoRecuperado>> {

  static final int MAXIMO = 3;
  static final int CANDIDATOS = 20;
  static final int A_FILTRAR = 10;

  /** Umbrales medidos con docs/evals/conocimiento/casos.yaml (ver el informe de la medición). */
  public static final PoliticaRelevancia POLITICA = new PoliticaRelevancia(0.35, 0.1);

  private final BaseConocimientoRepository repositorio;
  private final Vectorizador vectorizador;

  public BuscarConocimientoUseCase(
      BaseConocimientoRepository repositorio, Vectorizador vectorizador) {
    this.repositorio = repositorio;
    this.vectorizador = vectorizador;
  }

  @Override
  public List<FragmentoRecuperado> execute(String pregunta) {
    if (pregunta == null || pregunta.isBlank()) {
      return List.of();
    }
    float[] vector =
        vectorizador.vectorizar(List.of(pregunta.strip())).map(v -> v.get(0)).orElse(null);
    List<FragmentoRecuperado> candidatos =
        repositorio.buscar(pregunta, vector, ModoBusqueda.HIBRIDA, CANDIDATOS, A_FILTRAR).stream()
            .filter(f -> !OrdenesAlAsistente.contiene(f.texto()))
            .toList();
    return POLITICA.relevantes(candidatos, MAXIMO);
  }
}
