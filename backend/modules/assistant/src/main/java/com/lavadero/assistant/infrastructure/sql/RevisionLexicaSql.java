package com.lavadero.assistant.infrastructure.sql;

import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Segunda revisión del validador (spec 030), sobre el texto que de verdad se va a ejecutar y sin
 * depender del árbol de JSqlParser. La primera versión solo recorría el árbol, y la revisión de
 * seguridad del 7 dic encontró rincones que el recorrido no visita: funciones dentro de {@code
 * FILTER (...)}, {@code OVER (...)} y {@code WITHIN GROUP}, subconsultas en {@code ORDER BY},
 * {@code OFFSET} o {@code GROUPING SETS}. Aquí cada palabra cuenta, esté donde esté:
 *
 * <ul>
 *   <li>una palabra seguida de {@code (} es una función permitida o una palabra de la estructura de
 *       SQL ({@code in (}, {@code from (}, {@code filter (}…);
 *   <li>nada de catálogos ni tipos del sistema ({@code pg_*}, {@code regclass}…), ni ventanas,
 *       {@code OFFSET}, {@code FETCH}, {@code GROUPING}, {@code DISTINCT ON}, {@code ^},
 *       identificadores entre comillas, {@code $};
 *   <li>los casts ({@code ::tipo}) solo a tipos simples;
 *   <li>como mucho 4 referencias a las vistas (sin productos cruzados enormes).
 * </ul>
 */
final class RevisionLexicaSql {

  static final int MAX_VISTAS = 4;

  private static final Set<String> VISTAS = Set.of("ia_ventas", "ia_reservas", "ia_gastos");

  /** Palabras de SQL que pueden ir antes de un paréntesis sin ser una llamada a función. */
  private static final Set<String> ESTRUCTURA =
      Set.of(
          "select",
          "from",
          "where",
          "and",
          "or",
          "not",
          "in",
          "exists",
          "as",
          "on",
          "join",
          "inner",
          "left",
          "right",
          "full",
          "outer",
          "cross",
          "by",
          "having",
          "when",
          "then",
          "else",
          "case",
          "filter",
          "cast",
          "extract",
          "with",
          "union",
          "all",
          "any",
          "some",
          "between",
          "is",
          "like",
          "ilike",
          "distinct",
          "intersect",
          "except",
          "numeric",
          "decimal",
          "varchar");

  private static final Set<String> TIPOS =
      Set.of(
          "numeric",
          "decimal",
          "int",
          "integer",
          "bigint",
          "smallint",
          "text",
          "varchar",
          "date",
          "float",
          "real",
          "double",
          "precision",
          "boolean");

  /** Tipos que convierten texto en objetos del sistema (revelan qué existe en la base). */
  private static final Set<String> TIPOS_DEL_SISTEMA =
      Set.of(
          "regclass",
          "regrole",
          "regproc",
          "regprocedure",
          "regoper",
          "regoperator",
          "regtype",
          "regnamespace",
          "regconfig",
          "regdictionary",
          "regcollation");

  private static final Set<String> PROHIBIDAS =
      Set.of(
          "over",
          "within",
          "window",
          "grouping",
          "rollup",
          "cube",
          "offset",
          "fetch",
          "lateral",
          "tablesample",
          "recursive",
          "into",
          "for",
          "lock",
          "collate",
          "returning",
          "only",
          "user",
          "current_user",
          "session_user",
          "system_user",
          "current_role",
          "current_schema",
          "current_catalog",
          "current_date",
          "current_time",
          "current_timestamp",
          "localtime",
          "localtimestamp",
          "information_schema",
          "set_config",
          "current_setting",
          "xml");

  private RevisionLexicaSql() {}

  /** Palabras que cierran una lista de fuentes ({@code from a, b}). */
  private static final Set<String> FIN_DE_FUENTES =
      Set.of(
          "where",
          "group",
          "order",
          "having",
          "limit",
          "union",
          "intersect",
          "except",
          "on",
          "select");

  /**
   * @param ctes nombres de los CTE del nivel superior (fuentes válidas además de las vistas)
   */
  static void revisar(String sql, Set<String> funciones, Set<String> ctes) {
    List<String> fichas = fichas(sql);
    revisarFuentes(fichas, ctes);
    int vistas = 0;
    for (int i = 0; i < fichas.size(); i++) {
      String f = fichas.get(i);
      if (!esPalabra(f)) {
        continue;
      }
      if (PROHIBIDAS.contains(f) || TIPOS_DEL_SISTEMA.contains(f) || f.startsWith("pg_")) {
        throw rechazo("No permitido: " + f);
      }
      String siguiente = i + 1 < fichas.size() ? fichas.get(i + 1) : "";
      // "ia_ventas.precio" califica una columna; solo cuenta la vista usada como fuente.
      if (VISTAS.contains(f) && !".".equals(siguiente) && ++vistas > MAX_VISTAS) {
        throw rechazo("Demasiadas referencias a las vistas");
      }
      if ("(".equals(siguiente) && !funciones.contains(f) && !ESTRUCTURA.contains(f)) {
        throw rechazo("Función no permitida: " + f);
      }
      if ("distinct".equals(f) && "on".equals(siguiente)) {
        throw rechazo("No se permite DISTINCT ON");
      }
      String anterior = i > 0 ? fichas.get(i - 1) : "";
      if ("::".equals(anterior) && !TIPOS.contains(f)) {
        throw rechazo("Conversión no permitida a " + f);
      }
    }
  }

  /**
   * Después de {@code FROM}, {@code JOIN} o de una coma dentro de una lista de fuentes solo puede
   * ir una vista, un CTE o un paréntesis (subconsulta), en cualquier nivel de anidamiento. El
   * {@code FROM} dentro de {@code extract(...)} o {@code trim(...)} no es una fuente.
   */
  private static void revisarFuentes(List<String> fichas, Set<String> ctes) {
    boolean[] enFuentes = new boolean[fichas.size() + 1];
    boolean[] sinFuentes = new boolean[fichas.size() + 1];
    int nivel = 0;
    for (int i = 0; i < fichas.size(); i++) {
      String f = fichas.get(i);
      String siguiente = i + 1 < fichas.size() ? fichas.get(i + 1) : "";
      switch (f) {
        case "(" -> {
          nivel++;
          enFuentes[nivel] = false;
          String anterior = i > 0 ? fichas.get(i - 1) : "";
          sinFuentes[nivel] = "extract".equals(anterior) || "trim".equals(anterior);
        }
        case ")" -> nivel = Math.max(0, nivel - 1);
        case "from", "join" -> {
          if (sinFuentes[nivel]) {
            continue;
          }
          enFuentes[nivel] = true;
          exigirFuente(siguiente, ctes);
        }
        case "," -> {
          if (enFuentes[nivel]) {
            exigirFuente(siguiente, ctes);
          }
        }
        default -> {
          if (FIN_DE_FUENTES.contains(f)) {
            enFuentes[nivel] = false;
          }
        }
      }
    }
  }

  private static void exigirFuente(String ficha, Set<String> ctes) {
    if (!"(".equals(ficha) && !VISTAS.contains(ficha) && !ctes.contains(ficha)) {
      throw rechazo("Tabla no permitida: " + ficha);
    }
  }

  /** Palabras en minúsculas, '::' y símbolos sueltos; el contenido de los textos se descarta. */
  static List<String> fichas(String sql) {
    List<String> fichas = new ArrayList<>();
    int i = 0;
    while (i < sql.length()) {
      char c = sql.charAt(i);
      if (Character.isWhitespace(c)) {
        i++;
      } else if (c == '\'') {
        int j = i + 1;
        while (true) {
          if (j >= sql.length()) {
            throw rechazo("Texto sin cerrar");
          }
          if (sql.charAt(j) == '\'') {
            if (j + 1 < sql.length() && sql.charAt(j + 1) == '\'') {
              j += 2;
              continue;
            }
            break;
          }
          j++;
        }
        fichas.add("'texto'");
        i = j + 1;
      } else if (Character.isLetter(c) || c == '_') {
        int j = i;
        while (j < sql.length()
            && (Character.isLetterOrDigit(sql.charAt(j)) || sql.charAt(j) == '_')) {
          j++;
        }
        String palabra = sql.substring(i, j).toLowerCase(Locale.ROOT);
        if (j < sql.length()
            && sql.charAt(j) == '\''
            && ("e".equals(palabra) || "u".equals(palabra))) {
          throw rechazo("No se permiten textos con escapes");
        }
        fichas.add(palabra);
        i = j;
      } else if (Character.isDigit(c)) {
        int j = i;
        while (j < sql.length() && (Character.isDigit(sql.charAt(j)) || sql.charAt(j) == '.')) {
          j++;
        }
        fichas.add("0");
        i = j;
      } else if (c == ':' && i + 1 < sql.length() && sql.charAt(i + 1) == ':') {
        fichas.add("::");
        i += 2;
      } else if (c == '"' || c == '$' || c == '^' || c == '\\' || c == '&' || c == '@') {
        throw rechazo("Carácter no permitido: " + c);
      } else {
        fichas.add(String.valueOf(c));
        i++;
      }
    }
    return fichas;
  }

  private static boolean esPalabra(String ficha) {
    return !ficha.isEmpty() && (Character.isLetter(ficha.charAt(0)) || ficha.charAt(0) == '_');
  }

  private static ConsultaDatosRechazada rechazo(String motivo) {
    return ConsultaDatosRechazada.porValidador(motivo);
  }
}
