package com.lavadero.assistant.infrastructure.persistence;

import com.lavadero.assistant.application.dto.ResultadoConsulta;
import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import com.lavadero.assistant.application.port.EjecutorConsultasDatos;
import com.lavadero.assistant.application.port.ValidadorConsultas;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ejecuta el SQL del modelo (ya validado) sin confiar en él. Todo pasa en la transacción que abre
 * este método, después de que el aspecto de tenant fija {@code app.current_tenant_id}:
 *
 * <ol>
 *   <li>fija {@code app.ia_alcance} ('TODAS' o la sucursal), sin el cual las vistas no devuelven
 *       nada;
 *   <li>la transacción pasa a solo lectura, con {@code statement_timeout} de 3 s, y cambia al rol
 *       {@code lavadero_ia_lector}, que solo puede leer las vistas {@code ia_*};
 *   <li>después de ejecutar, comprueba que el tenant, el alcance, el rol, el tiempo límite y el
 *       solo lectura siguen iguales. Si algo los cambió, se descartan las filas.
 * </ol>
 *
 * <p>Límite conocido: PostgreSQL no deja quitarle {@code set_config} a un rol, así que una consulta
 * podría cambiar un ajuste y restaurarlo antes de terminar, y el paso 3 no lo vería. La barrera
 * contra eso es el validador (capa 2, lista cerrada de funciones); el paso 3 es una red secundaria.
 *
 * <p>Los {@code set local} terminan con la transacción: la conexión vuelve limpia al pool.
 */
@Repository
public class EjecutorConsultasDatosJdbc implements EjecutorConsultasDatos {

  static final String ROL_LECTOR = "lavadero_ia_lector";
  static final int MAX_COLUMNAS = 12;
  private static final Logger LOG = LoggerFactory.getLogger(EjecutorConsultasDatosJdbc.class);

  private final JdbcTemplate jdbc;

  /** Público para el evaluador de la spec 030, que lo usa sin Spring. */
  public EjecutorConsultasDatosJdbc(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public ResultadoConsulta ejecutar(String sql, UUID sucursalId) {
    String tenant = ajuste("app.current_tenant_id");
    if (tenant == null || tenant.isBlank()) {
      throw new IllegalStateException("Consulta de datos sin negocio en la sesión");
    }
    String alcance = sucursalId == null ? "TODAS" : sucursalId.toString();
    jdbc.queryForObject("select set_config('app.ia_alcance', ?, true)", String.class, alcance);
    jdbc.execute("set transaction read only");
    jdbc.execute("set local statement_timeout = '3s'");
    jdbc.execute("set local role " + ROL_LECTOR);

    ResultadoConsulta resultado;
    try {
      resultado = jdbc.query(con -> preparar(con.prepareStatement(sql)), this::leer);
    } catch (DataAccessException e) {
      throw ConsultaDatosRechazada.porLaBase(mensajeDeLaBase(e));
    }

    String tenantDespues = ajuste("app.current_tenant_id");
    String alcanceDespues = ajuste("app.ia_alcance");
    String rolDespues = jdbc.queryForObject("select current_user", String.class);
    if (!tenant.equals(tenantDespues)
        || !alcance.equals(alcanceDespues)
        || !ROL_LECTOR.equals(rolDespues)
        || !"3s".equals(ajuste("statement_timeout"))
        || !"on".equals(ajuste("transaction_read_only"))) {
      LOG.warn(
          "Asistente de datos: la consulta cambió la sesión (tenant {} → {}, rol {}); se descartan"
              + " las filas",
          tenant,
          tenantDespues,
          rolDespues);
      throw new IllegalStateException("La consulta alteró la sesión");
    }
    return Objects.requireNonNull(resultado);
  }

  private String ajuste(String nombre) {
    return jdbc.queryForObject("select current_setting(?, true)", String.class, nombre);
  }

  private static PreparedStatement preparar(PreparedStatement ps) throws SQLException {
    ps.setMaxRows(ValidadorConsultas.LIMITE_FILAS + 1);
    return ps;
  }

  private ResultadoConsulta leer(ResultSet rs) throws SQLException {
    ResultSetMetaData meta = rs.getMetaData();
    int n = meta.getColumnCount();
    if (n > MAX_COLUMNAS) {
      throw ConsultaDatosRechazada.porValidador("más de " + MAX_COLUMNAS + " columnas");
    }
    List<String> columnas = new ArrayList<>();
    List<String> tipos = new ArrayList<>();
    for (int i = 1; i <= n; i++) {
      columnas.add(meta.getColumnLabel(i));
      tipos.add(tipo(meta.getColumnType(i)));
    }
    List<List<Object>> filas = new ArrayList<>();
    boolean truncado = false;
    while (rs.next()) {
      if (filas.size() == ValidadorConsultas.LIMITE_FILAS) {
        truncado = true;
        break;
      }
      List<Object> fila = new ArrayList<>(n);
      for (int i = 1; i <= n; i++) {
        fila.add(presentable(rs.getObject(i)));
      }
      filas.add(fila);
    }
    return new ResultadoConsulta(columnas, tipos, filas, truncado);
  }

  static String tipo(int sqlType) {
    return switch (sqlType) {
      case Types.NUMERIC, Types.DECIMAL, Types.DOUBLE, Types.FLOAT, Types.REAL -> "decimal";
      case Types.INTEGER, Types.BIGINT, Types.SMALLINT, Types.TINYINT -> "entero";
      default -> "texto";
    };
  }

  static Object presentable(Object valor) {
    return switch (valor) {
      case null -> null;
      case BigDecimal d -> d.setScale(2, RoundingMode.HALF_UP);
      case Double d -> BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP);
      case Float f -> BigDecimal.valueOf(f).setScale(2, RoundingMode.HALF_UP);
      case Number num -> num.longValue();
      case Boolean b -> b;
      case Date d -> d.toLocalDate().toString();
      case Timestamp t -> t.toLocalDateTime().toString();
      default -> valor.toString();
    };
  }

  /**
   * Lo que se le devuelve al modelo para que corrija. Solo los errores de la clase 42 (sintaxis,
   * columna o función que no existe, permisos) van con el texto de Postgres, que nombra
   * identificadores pero no valores. Cualquier otro (p. ej. 22P02, "invalid input syntax ...: \"<un
   * valor>\"") podría llevar datos dentro: va solo el código.
   */
  static String mensajeDeLaBase(DataAccessException e) {
    Throwable causa = e.getMostSpecificCause();
    String estado = causa instanceof SQLException sql ? sql.getSQLState() : null;
    if ("57014".equals(estado)) {
      return "la consulta tardó más de 3 segundos";
    }
    if (estado == null || !estado.startsWith("42") || causa.getMessage() == null) {
      return "error de la base " + (estado == null ? "desconocido" : estado);
    }
    String mensaje = causa.getMessage();
    int salto = mensaje.indexOf('\n');
    return salto < 0 ? mensaje : mensaje.substring(0, salto);
  }
}
