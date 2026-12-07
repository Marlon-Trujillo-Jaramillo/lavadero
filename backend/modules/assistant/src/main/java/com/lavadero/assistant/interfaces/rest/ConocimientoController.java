package com.lavadero.assistant.interfaces.rest;

import com.lavadero.assistant.application.command.GuardarDocumentoConocimientoCommand;
import com.lavadero.assistant.application.dto.DocumentoConocimientoDto;
import com.lavadero.assistant.application.dto.FragmentoEncontradoDto;
import com.lavadero.assistant.application.usecase.BuscarConocimientoUseCase;
import com.lavadero.assistant.application.usecase.EliminarDocumentoConocimientoUseCase;
import com.lavadero.assistant.application.usecase.GuardarDocumentoConocimientoUseCase;
import com.lavadero.assistant.application.usecase.ListarDocumentosConocimientoUseCase;
import com.lavadero.assistant.application.usecase.RevectorizarConocimientoUseCase;
import com.lavadero.assistant.interfaces.rest.dto.DocumentoConocimientoRequest;
import com.lavadero.assistant.interfaces.rest.dto.ProbarPreguntaRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Base de conocimiento del negocio (spec 029): solo el dueño. */
@RestController
@PreAuthorize("hasRole('ADMIN_TENANT')")
public class ConocimientoController {

  private static final String BASE = "/api/v1/conocimiento";

  private final ListarDocumentosConocimientoUseCase listar;
  private final GuardarDocumentoConocimientoUseCase guardar;
  private final EliminarDocumentoConocimientoUseCase eliminar;
  private final RevectorizarConocimientoUseCase revectorizar;
  private final BuscarConocimientoUseCase buscar;

  public ConocimientoController(
      ListarDocumentosConocimientoUseCase listar,
      GuardarDocumentoConocimientoUseCase guardar,
      EliminarDocumentoConocimientoUseCase eliminar,
      RevectorizarConocimientoUseCase revectorizar,
      BuscarConocimientoUseCase buscar) {
    this.listar = listar;
    this.guardar = guardar;
    this.eliminar = eliminar;
    this.revectorizar = revectorizar;
    this.buscar = buscar;
  }

  @GetMapping(BASE + "/documentos")
  public List<DocumentoConocimientoDto> listar() {
    return listar.execute(null);
  }

  @PostMapping(BASE + "/documentos")
  public ResponseEntity<Map<String, UUID>> crear(
      @Valid @RequestBody DocumentoConocimientoRequest r) {
    UUID id = guardar.execute(comando(null, r));
    return ResponseEntity.created(URI.create(BASE + "/documentos/" + id)).body(Map.of("id", id));
  }

  @PutMapping(BASE + "/documentos/{id}")
  public ResponseEntity<Void> editar(
      @PathVariable UUID id, @Valid @RequestBody DocumentoConocimientoRequest r) {
    guardar.execute(comando(id, r));
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping(BASE + "/documentos/{id}")
  public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
    eliminar.execute(id);
    return ResponseEntity.noContent().build();
  }

  @PostMapping(BASE + "/revectorizar")
  public Map<String, Integer> revectorizar() {
    return Map.of("completados", revectorizar.execute(null));
  }

  /** Lo que encontraría el asistente, sin llamar al modelo. */
  @PostMapping(BASE + "/probar")
  public List<FragmentoEncontradoDto> probar(@Valid @RequestBody ProbarPreguntaRequest r) {
    return buscar.execute(r.pregunta()).stream().map(FragmentoEncontradoDto::de).toList();
  }

  private static GuardarDocumentoConocimientoCommand comando(
      UUID id, DocumentoConocimientoRequest r) {
    return new GuardarDocumentoConocimientoCommand(
        id, r.titulo(), r.categoria(), r.contenido(), r.activo() == null || r.activo());
  }
}
