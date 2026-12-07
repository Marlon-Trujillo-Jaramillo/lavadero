package com.lavadero.assistant.domain.model;

import com.lavadero.shared.domain.AggregateRoot;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un texto que el dueño escribe para que el asistente responda con él: una política, una pregunta
 * frecuente, unos cuidados (spec 029). El asistente nunca lo muestra entero: lo parte en fragmentos
 * ({@link Fragmentador}) y cita el título.
 */
public class DocumentoConocimiento extends AggregateRoot<UUID> {

  public static final int TITULO_MAX = 120;
  public static final int CONTENIDO_MAX = 8000;

  private final UUID tenantId;
  private final String titulo;
  private final CategoriaConocimiento categoria;
  private final String contenido;
  private final boolean activo;
  private final Instant creadoEn;
  private final Instant actualizadoEn;

  public DocumentoConocimiento(
      UUID id,
      UUID tenantId,
      String titulo,
      CategoriaConocimiento categoria,
      String contenido,
      boolean activo,
      Instant creadoEn,
      Instant actualizadoEn) {
    super(id);
    this.tenantId = Objects.requireNonNull(tenantId, "tenantId no puede ser nulo");
    this.titulo = limpio(titulo, "El título", TITULO_MAX);
    this.categoria = Objects.requireNonNull(categoria, "La categoría es obligatoria");
    this.contenido = limpio(contenido, "El contenido", CONTENIDO_MAX);
    this.activo = activo;
    this.creadoEn = Objects.requireNonNull(creadoEn, "creadoEn no puede ser nulo");
    this.actualizadoEn = Objects.requireNonNull(actualizadoEn, "actualizadoEn no puede ser nulo");
  }

  public static DocumentoConocimiento nuevo(
      UUID tenantId,
      String titulo,
      CategoriaConocimiento categoria,
      String contenido,
      Instant ahora) {
    return new DocumentoConocimiento(
        UUID.randomUUID(), tenantId, titulo, categoria, contenido, true, ahora, ahora);
  }

  public DocumentoConocimiento editado(
      String titulo,
      CategoriaConocimiento categoria,
      String contenido,
      boolean activo,
      Instant ahora) {
    return new DocumentoConocimiento(
        getId(), tenantId, titulo, categoria, contenido, activo, creadoEn, ahora);
  }

  private static String limpio(String valor, String campo, int maximo) {
    String texto = valor == null ? "" : valor.strip();
    if (texto.isEmpty() || texto.length() > maximo) {
      throw new IllegalArgumentException(campo + " debe tener entre 1 y " + maximo + " caracteres");
    }
    return texto;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public String getTitulo() {
    return titulo;
  }

  public CategoriaConocimiento getCategoria() {
    return categoria;
  }

  public String getContenido() {
    return contenido;
  }

  public boolean isActivo() {
    return activo;
  }

  public Instant getCreadoEn() {
    return creadoEn;
  }

  public Instant getActualizadoEn() {
    return actualizadoEn;
  }
}
