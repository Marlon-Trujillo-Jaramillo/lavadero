package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.dto.DocumentoConocimientoDto;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.shared.application.UseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListarDocumentosConocimientoUseCase
    implements UseCase<Void, List<DocumentoConocimientoDto>> {

  private final BaseConocimientoRepository repositorio;

  public ListarDocumentosConocimientoUseCase(BaseConocimientoRepository repositorio) {
    this.repositorio = repositorio;
  }

  @Override
  @Transactional(readOnly = true)
  public List<DocumentoConocimientoDto> execute(Void input) {
    return repositorio.listar().stream().map(DocumentoConocimientoDto::de).toList();
  }
}
