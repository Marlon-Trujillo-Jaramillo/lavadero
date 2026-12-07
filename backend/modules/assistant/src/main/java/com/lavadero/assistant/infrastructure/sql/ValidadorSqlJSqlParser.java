package com.lavadero.assistant.infrastructure.sql;

import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import com.lavadero.assistant.application.port.ValidadorConsultas;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.TimeKeyExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.StatementVisitor;
import net.sf.jsqlparser.statement.select.Limit;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.WithItem;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Component;

/**
 * Validador de la capa 2 con JSqlParser. Trabaja con lista de lo permitido: un solo SELECT, solo
 * las vistas {@code ia_*} (o CTE propios), solo funciones de una lista cerrada y siempre con {@code
 * LIMIT}. Cualquier otra cosa, incluida una falla del analizador, se rechaza.
 */
@Component
public class ValidadorSqlJSqlParser implements ValidadorConsultas {

  private static final int MAX_CARACTERES = 2000;
  private static final int MAX_TEXTO = 100;

  private static final Set<String> TABLAS = Set.of("ia_ventas", "ia_reservas", "ia_gastos");

  private static final Set<String> FUNCIONES =
      Set.of(
          "sum",
          "count",
          "avg",
          "min",
          "max",
          "round",
          "coalesce",
          "nullif",
          "date_trunc",
          "extract",
          "date_part",
          "lower",
          "upper",
          "trim",
          "abs",
          "greatest",
          "least",
          "to_char");

  private static final Set<String> COLUMNAS_PROHIBIDAS =
      Set.of(
          "current_user",
          "session_user",
          "user",
          "current_role",
          "current_schema",
          "current_catalog",
          "current_date",
          "current_time",
          "current_timestamp",
          "localtime",
          "localtimestamp");

  public ValidadorSqlJSqlParser() {}

  @Override
  public String validar(String sql) {
    try {
      return revisar(sql);
    } catch (ConsultaDatosRechazada e) {
      throw e;
    } catch (Exception | StackOverflowError e) {
      throw ConsultaDatosRechazada.porValidador("No se pudo analizar el SQL");
    }
  }

  private String revisar(String sql) throws Exception {
    if (sql == null || sql.isBlank()) {
      throw rechazo("SQL vacío");
    }
    if (sql.length() > MAX_CARACTERES) {
      throw rechazo("SQL demasiado largo");
    }
    if (sql.contains("--") || sql.contains("/*")) {
      throw rechazo("No se permiten comentarios");
    }
    String limpio = sql.strip();
    if (limpio.endsWith(";")) {
      limpio = limpio.substring(0, limpio.length() - 1).strip();
    }
    if (limpio.contains(";")) {
      throw rechazo("Solo se permite una sentencia");
    }

    List<Statement> sentencias = CCJSqlParserUtil.parseStatements(limpio).getStatements();
    if (sentencias.size() != 1 || !(sentencias.get(0) instanceof Select select)) {
      throw rechazo("Solo se permite un SELECT");
    }

    Inspector inspector = new Inspector();
    inspector.inspeccionar(select);
    aplicarLimite(select);
    String sqlFinal = select.toString();
    RevisionLexicaSql.revisar(sqlFinal, FUNCIONES, inspector.ctes);
    return sqlFinal;
  }

  private static void aplicarLimite(Select select) {
    Limit limite = select.getLimit();
    if (limite == null) {
      select.setLimit(nuevoLimite(LIMITE_FILAS));
      return;
    }
    if (limite.getRowCount() instanceof LongValue n && limite.getOffset() == null) {
      if (n.getValue() > LIMITE_FILAS) {
        select.setLimit(nuevoLimite(LIMITE_FILAS));
      }
      return;
    }
    throw rechazo("LIMIT debe ser un número entero");
  }

  private static Limit nuevoLimite(long filas) {
    return new Limit().withRowCount(new LongValue(filas));
  }

  private static ConsultaDatosRechazada rechazo(String motivo) {
    return ConsultaDatosRechazada.porValidador(motivo);
  }

  private static String nombre(String n) {
    if (n == null) {
      return "";
    }
    return n.replace("\"", "").replace("`", "").toLowerCase(Locale.ROOT);
  }

  /** Recorre todo el árbol y rechaza lo que no esté en las listas. */
  private static final class Inspector extends TablesNamesFinder<Void> {

    private final Set<String> ctes = new HashSet<>();

    /**
     * Solo cuentan como tablas válidas los CTE del nivel superior, registrados antes de recorrer:
     * así el resultado no depende del orden de la visita (un CTE anidado que se llame como una
     * tabla real no la habilita en otra parte de la consulta).
     */
    void inspeccionar(Select select) {
      init(false);
      if (select.getWithItemsList() != null) {
        for (WithItem<?> w : select.getWithItemsList()) {
          if (w.isRecursive()) {
            throw rechazo("No se permite WITH RECURSIVE");
          }
          if (!(w.getParenthesedStatement() instanceof Select)) {
            throw rechazo("Un CTE no es un SELECT");
          }
          ctes.add(nombre(w.getAliasName()));
        }
      }
      select.accept((StatementVisitor<Void>) this, null);
    }

    @Override
    public <S> Void visit(PlainSelect plain, S contexto) {
      if (plain.getIntoTables() != null || plain.getIntoTempTable() != null) {
        throw rechazo("No se permite INTO");
      }
      if (plain.getForMode() != null) {
        throw rechazo("No se permite FOR UPDATE/SHARE");
      }
      return super.visit(plain, contexto);
    }

    @Override
    public <S> Void visit(WithItem<?> item, S contexto) {
      if (item.isRecursive()) {
        throw rechazo("No se permite WITH RECURSIVE");
      }
      if (!(item.getParenthesedStatement() instanceof Select)) {
        throw rechazo("Un CTE no es un SELECT");
      }
      return super.visit(item, contexto);
    }

    @Override
    public <S> Void visit(Table tabla, S contexto) {
      if (tabla.getSchemaName() != null
          || tabla.getDatabase() != null && tabla.getDatabase().getDatabaseName() != null) {
        throw rechazo("No se permite esquema en las tablas");
      }
      String n = nombre(tabla.getName());
      if (!TABLAS.contains(n) && !ctes.contains(n)) {
        throw rechazo("Tabla no permitida: " + n);
      }
      return null;
    }

    @Override
    public <S> Void visit(Function funcion, S contexto) {
      String n = funcion.getName();
      if (n == null || n.contains(".") || !FUNCIONES.contains(nombre(n))) {
        throw rechazo("Función no permitida: " + n);
      }
      return super.visit(funcion, contexto);
    }

    @Override
    public <S> Void visit(Column columna, S contexto) {
      if (columna.getTable() == null
          && columna.getColumnName() != null
          && COLUMNAS_PROHIBIDAS.contains(nombre(columna.getColumnName()))) {
        throw rechazo("No permitido: " + columna.getColumnName());
      }
      return null;
    }

    @Override
    public <S> Void visit(TimeKeyExpression expresion, S contexto) {
      throw rechazo("No permitido: " + expresion);
    }

    @Override
    public <S> Void visit(StringValue texto, S contexto) {
      if (texto.getValue() != null && texto.getValue().length() > MAX_TEXTO) {
        throw rechazo("Texto demasiado largo");
      }
      return null;
    }
  }
}
