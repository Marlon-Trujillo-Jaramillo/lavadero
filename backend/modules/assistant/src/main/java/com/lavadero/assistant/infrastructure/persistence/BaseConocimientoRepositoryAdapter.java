package com.lavadero.assistant.infrastructure.persistence;

import com.lavadero.assistant.domain.model.CategoriaConocimiento;
import com.lavadero.assistant.domain.model.DocumentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoConocimiento;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.ModoBusqueda;
import com.lavadero.assistant.domain.model.ResumenDocumento;
import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * SQL directo, como inventario: pgvector y tsvector no tienen tipo en JPA y las consultas son a la
 * medida. RLS aplica igual: cada método abre (o se une a) una transacción, y el aspecto de tenant
 * fija {@code app.current_tenant_id} al abrirla.
 */
@Repository
class BaseConocimientoRepositoryAdapter implements BaseConocimientoRepository {

  /** Constante de Reciprocal Rank Fusion: la de la publicación original (Cormack et al., 2009). */
  static final int RRF_K = 60;

  private static final String COLUMNAS_DOCUMENTO =
      "d.id, d.tenant_id, d.titulo, d.categoria, d.contenido, d.activo, d.creado_en,"
          + " d.actualizado_en";

  /**
   * La pregunta se vuelve una búsqueda con O ("pued | cancel | mult") y no con Y: con Y una
   * pregunta de cinco palabras casi nunca encuentra nada. Sin tildes y con raíces en español.
   */
  private static final String BUSQUEDA =
      """
      with consulta as (
          select nullif(replace(plainto_tsquery('spanish', public.f_unaccent(:pregunta))::text,
                                ' & ', ' | '), '')::tsquery as q
      ),
      coincidencias as (
          select f.id, ts_rank_cd(f.tsv, c.q)::float8 as rango
          from fragmento_conocimiento f
          join documento_conocimiento d on d.id = f.documento_id and d.activo
          cross join consulta c
          where :usarTexto and c.q is not null and f.tsv @@ c.q
      ),
      texto as (
          select id, rango, (row_number() over (order by rango desc, id))::int as pos
          from coincidencias
          order by pos
          limit :candidatos
      ),
      vec as (
          select f.id, 1 - (f.embedding <=> cast(:vector as vector)) as similitud,
                 (row_number() over (order by f.embedding <=> cast(:vector as vector), f.id))::int as pos
          from fragmento_conocimiento f
          join documento_conocimiento d on d.id = f.documento_id and d.activo
          where :usarVector and f.embedding is not null
          order by pos
          limit :candidatos
      )
      select f.id, f.documento_id, f.titulo, f.texto,
             t.pos as pos_texto, t.rango, v.pos as pos_vector, v.similitud,
             coalesce(1.0 / (:k + t.pos), 0) + coalesce(1.0 / (:k + v.pos), 0) as puntaje
      from texto t
      full join vec v on v.id = t.id
      join fragmento_conocimiento f on f.id = coalesce(t.id, v.id)
      order by puntaje desc, f.id
      limit :limite
      """;

  private final NamedParameterJdbcTemplate jdbc;

  BaseConocimientoRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void guardar(DocumentoConocimiento d, List<FragmentoConocimiento> fragmentos) {
    jdbc.update(
        "insert into documento_conocimiento (id, tenant_id, titulo, categoria, contenido, activo,"
            + " creado_en, actualizado_en) values (:id, :tenantId, :titulo, :categoria,"
            + " :contenido, :activo, :creadoEn, :actualizadoEn)"
            + " on conflict (id) do update set titulo = excluded.titulo,"
            + " categoria = excluded.categoria, contenido = excluded.contenido,"
            + " activo = excluded.activo, actualizado_en = excluded.actualizado_en",
        new MapSqlParameterSource()
            .addValue("id", d.getId())
            .addValue("tenantId", d.getTenantId())
            .addValue("titulo", d.getTitulo())
            .addValue("categoria", d.getCategoria().name())
            .addValue("contenido", d.getContenido())
            .addValue("activo", d.isActivo())
            .addValue("creadoEn", Timestamp.from(d.getCreadoEn()))
            .addValue("actualizadoEn", Timestamp.from(d.getActualizadoEn())));
    jdbc.update(
        "delete from fragmento_conocimiento where documento_id = :id",
        new MapSqlParameterSource("id", d.getId()));
    jdbc.batchUpdate(
        "insert into fragmento_conocimiento (id, tenant_id, documento_id, orden, titulo, texto,"
            + " embedding) values (:id, :tenantId, :documentoId, :orden, :titulo, :texto,"
            + " cast(:embedding as vector))",
        fragmentos.stream()
            .map(
                f ->
                    new MapSqlParameterSource()
                        .addValue("id", f.id())
                        .addValue("tenantId", d.getTenantId())
                        .addValue("documentoId", d.getId())
                        .addValue("orden", f.orden())
                        .addValue("titulo", f.titulo())
                        .addValue("texto", f.texto())
                        .addValue("embedding", literal(f.embedding())))
            .toArray(MapSqlParameterSource[]::new));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<DocumentoConocimiento> buscar(UUID id) {
    return jdbc
        .query(
            "select " + COLUMNAS_DOCUMENTO + " from documento_conocimiento d where d.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> documento(rs))
        .stream()
        .findFirst();
  }

  @Override
  @Transactional(readOnly = true)
  public List<ResumenDocumento> listar() {
    return jdbc.query(
        "select "
            + COLUMNAS_DOCUMENTO
            + ", count(f.id) as fragmentos, count(f.id) filter (where f.embedding is null)"
            + " as sin_vector from documento_conocimiento d"
            + " left join fragmento_conocimiento f on f.documento_id = d.id"
            + " group by d.id order by d.categoria, lower(d.titulo)",
        new MapSqlParameterSource(),
        (rs, n) ->
            new ResumenDocumento(documento(rs), rs.getInt("fragmentos"), rs.getInt("sin_vector")));
  }

  @Override
  @Transactional
  public boolean eliminar(UUID id) {
    return jdbc.update(
            "delete from documento_conocimiento where id = :id",
            new MapSqlParameterSource("id", id))
        > 0;
  }

  @Override
  @Transactional(readOnly = true)
  public List<FragmentoConocimiento> sinVector(int limite) {
    return jdbc.query(
        "select id, documento_id, orden, titulo, texto from fragmento_conocimiento"
            + " where embedding is null order by documento_id, orden limit :limite",
        new MapSqlParameterSource("limite", limite),
        (rs, n) ->
            new FragmentoConocimiento(
                rs.getObject("id", UUID.class),
                rs.getObject("documento_id", UUID.class),
                rs.getInt("orden"),
                rs.getString("titulo"),
                rs.getString("texto"),
                null));
  }

  @Override
  @Transactional
  public void fijarVectores(Map<UUID, float[]> vectores) {
    jdbc.batchUpdate(
        "update fragmento_conocimiento set embedding = cast(:embedding as vector) where id = :id",
        vectores.entrySet().stream()
            .map(
                e ->
                    new MapSqlParameterSource()
                        .addValue("id", e.getKey())
                        .addValue("embedding", literal(e.getValue())))
            .toArray(MapSqlParameterSource[]::new));
  }

  @Override
  @Transactional(readOnly = true)
  public List<FragmentoRecuperado> buscar(
      String pregunta, float[] vector, ModoBusqueda modo, int candidatos, int limite) {
    boolean usarVector = vector != null && modo != ModoBusqueda.TEXTO;
    return jdbc.query(
        BUSQUEDA,
        new MapSqlParameterSource()
            .addValue("pregunta", pregunta == null ? "" : pregunta)
            .addValue("vector", usarVector ? literal(vector) : null)
            .addValue("usarTexto", modo != ModoBusqueda.VECTOR)
            .addValue("usarVector", usarVector)
            .addValue("candidatos", candidatos)
            .addValue("limite", limite)
            .addValue("k", RRF_K),
        (rs, n) ->
            new FragmentoRecuperado(
                rs.getObject("id", UUID.class),
                rs.getObject("documento_id", UUID.class),
                rs.getString("titulo"),
                rs.getString("texto"),
                rs.getDouble("puntaje"),
                (Integer) rs.getObject("pos_texto", Integer.class),
                (Double) rs.getObject("rango", Double.class),
                (Integer) rs.getObject("pos_vector", Integer.class),
                (Double) rs.getObject("similitud", Double.class)));
  }

  /** pgvector acepta el vector como texto "[0.1,0.2,...]"; así no hace falta otra dependencia. */
  static String literal(float[] vector) {
    if (vector == null) {
      return null;
    }
    StringBuilder texto = new StringBuilder(vector.length * 10).append('[');
    for (int i = 0; i < vector.length; i++) {
      texto.append(i == 0 ? "" : ",").append(vector[i]);
    }
    return texto.append(']').toString();
  }

  private static DocumentoConocimiento documento(ResultSet rs) throws SQLException {
    return new DocumentoConocimiento(
        rs.getObject("id", UUID.class),
        rs.getObject("tenant_id", UUID.class),
        rs.getString("titulo"),
        CategoriaConocimiento.valueOf(rs.getString("categoria")),
        rs.getString("contenido"),
        rs.getBoolean("activo"),
        rs.getTimestamp("creado_en").toInstant(),
        rs.getTimestamp("actualizado_en").toInstant());
  }
}
