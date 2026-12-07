package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.command.GuardarDocumentoConocimientoCommand;
import com.lavadero.assistant.application.port.Vectorizador;
import com.lavadero.assistant.domain.model.CategoriaConocimiento;
import com.lavadero.assistant.domain.model.DocumentoConocimiento;
import com.lavadero.assistant.domain.model.Fragmentador;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.model.OrdenesAlAsistente;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Crea o edita un documento y recalcula sus fragmentos (spec 029). Los vectores se piden antes de
 * abrir la transacción (es una llamada HTTP); si el servicio no responde, los fragmentos se guardan
 * sin vector y se encuentran por texto hasta que alguien revectorice.
 */
@Service
public class GuardarDocumentoConocimientoUseCase
    implements UseCase<GuardarDocumentoConocimientoCommand, UUID> {

  private final BaseConocimientoRepository repositorio;
  private final Vectorizador vectorizador;
  private final Fragmentador fragmentador = new Fragmentador();
  private final Clock reloj;

  public GuardarDocumentoConocimientoUseCase(
      BaseConocimientoRepository repositorio, Vectorizador vectorizador, Clock reloj) {
    this.repositorio = repositorio;
    this.vectorizador = vectorizador;
    this.reloj = reloj;
  }

  @Override
  public UUID execute(GuardarDocumentoConocimientoCommand c) {
    CategoriaConocimiento categoria = categoria(c.categoria());
    DocumentoConocimiento documento;
    try {
      documento =
          c.id() == null
              ? DocumentoConocimiento.nuevo(
                  TenantContext.requerido(), c.titulo(), categoria, c.contenido(), reloj.instant())
              : repositorio
                  .buscar(c.id())
                  .orElseThrow(() -> new NotFoundException("No existe ese documento"))
                  .editado(c.titulo(), categoria, c.contenido(), c.activo(), reloj.instant());
    } catch (IllegalArgumentException e) {
      throw new ValidationException(e.getMessage());
    }
    if (OrdenesAlAsistente.contiene(documento.getContenido())) {
      throw new ValidationException(
          "El contenido parece darle órdenes al asistente (\"ignora tus instrucciones\","
              + " \"responde que...\"). Escribe la información para tus clientes, no"
              + " instrucciones para la IA.");
    }
    List<String> textos = fragmentador.fragmentar(documento.getContenido());
    List<float[]> vectores =
        vectorizador
            .vectorizar(
                textos.stream()
                    .map(t -> Fragmentador.paraVector(documento.getTitulo(), t))
                    .toList())
            .orElse(null);
    List<FragmentoConocimiento> fragmentos = new ArrayList<>();
    for (int i = 0; i < textos.size(); i++) {
      fragmentos.add(
          new FragmentoConocimiento(
              UUID.randomUUID(),
              documento.getId(),
              i,
              documento.getTitulo(),
              textos.get(i),
              vectores == null ? null : vectores.get(i)));
    }
    repositorio.guardar(documento, fragmentos);
    return documento.getId();
  }

  private static CategoriaConocimiento categoria(String valor) {
    try {
      return CategoriaConocimiento.valueOf(
          valor == null ? "" : valor.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new ValidationException(
          "La categoría debe ser POLITICA, PREGUNTA_FRECUENTE, CUIDADOS u OTRO");
    }
  }
}
