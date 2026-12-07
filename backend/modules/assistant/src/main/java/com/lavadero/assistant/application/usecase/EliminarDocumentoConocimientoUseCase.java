package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Borra el documento y, en cascada, sus fragmentos. */
@Service
public class EliminarDocumentoConocimientoUseCase implements UseCase<UUID, Void> {

  private final BaseConocimientoRepository repositorio;

  public EliminarDocumentoConocimientoUseCase(BaseConocimientoRepository repositorio) {
    this.repositorio = repositorio;
  }

  @Override
  @Transactional
  public Void execute(UUID id) {
    if (!repositorio.eliminar(id)) {
      throw new NotFoundException("No existe ese documento");
    }
    return null;
  }
}
