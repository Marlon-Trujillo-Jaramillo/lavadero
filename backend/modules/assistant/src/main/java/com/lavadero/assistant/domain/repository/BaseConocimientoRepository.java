package com.lavadero.assistant.domain.repository;

import com.lavadero.assistant.domain.model.DocumentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.ModoBusqueda;
import com.lavadero.assistant.domain.model.ResumenDocumento;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Documentos y fragmentos del negocio actual (RLS: nunca ve los de otro negocio). */
public interface BaseConocimientoRepository {

  /** Guarda el documento y reemplaza todos sus fragmentos, en una transacción. */
  void guardar(DocumentoConocimiento documento, List<FragmentoConocimiento> fragmentos);

  Optional<DocumentoConocimiento> buscar(UUID id);

  List<ResumenDocumento> listar();

  /**
   * @return false si no existía
   */
  boolean eliminar(UUID id);

  List<FragmentoConocimiento> sinVector(int limite);

  /** Fija el vector de cada fragmento ({@code id → vector}) en una sola transacción. */
  void fijarVectores(Map<UUID, float[]> vectores);

  /**
   * Búsqueda híbrida sobre los documentos activos: hasta {@code candidatos} por rama, fusionados
   * por RRF, los {@code limite} mejores. {@code vector} nulo = solo texto.
   */
  List<FragmentoRecuperado> buscar(
      String pregunta, float[] vector, ModoBusqueda modo, int candidatos, int limite);
}
