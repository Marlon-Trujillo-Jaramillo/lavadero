package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.Vectorizador;
import com.lavadero.assistant.domain.model.Fragmentador;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.shared.application.UseCase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Calcula el vector de los fragmentos que quedaron sin él (el servicio de embeddings estaba apagado
 * al guardarlos). Para en cuanto el servicio no responde. Devuelve cuántos completó.
 */
@Service
public class RevectorizarConocimientoUseCase implements UseCase<Void, Integer> {

  static final int LOTE = 64;
  static final int LOTES_MAX = 20;

  private final BaseConocimientoRepository repositorio;
  private final Vectorizador vectorizador;

  public RevectorizarConocimientoUseCase(
      BaseConocimientoRepository repositorio, Vectorizador vectorizador) {
    this.repositorio = repositorio;
    this.vectorizador = vectorizador;
  }

  @Override
  public Integer execute(Void input) {
    int completados = 0;
    for (int lote = 0; lote < LOTES_MAX; lote++) {
      List<FragmentoConocimiento> pendientes = repositorio.sinVector(LOTE);
      if (pendientes.isEmpty()) {
        break;
      }
      Optional<List<float[]>> vectores =
          vectorizador.vectorizar(
              pendientes.stream()
                  .map(f -> Fragmentador.paraVector(f.titulo(), f.texto()))
                  .toList());
      if (vectores.isEmpty()) {
        break;
      }
      Map<UUID, float[]> porFragmento = new HashMap<>();
      for (int i = 0; i < pendientes.size(); i++) {
        porFragmento.put(pendientes.get(i).id(), vectores.get().get(i));
      }
      repositorio.fijarVectores(porFragmento);
      completados += pendientes.size();
    }
    return completados;
  }
}
