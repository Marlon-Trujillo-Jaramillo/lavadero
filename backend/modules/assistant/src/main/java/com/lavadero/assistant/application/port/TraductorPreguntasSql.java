package com.lavadero.assistant.application.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * El modelo traduce una pregunta del dueño a SQL sobre las vistas {@code ia_*} (spec 030). Nunca ve
 * los resultados: solo escribe la consulta y un título. Vacío si el modelo no está disponible o
 * falla.
 */
public interface TraductorPreguntasSql {

  /**
   * @param erroresPrevios por qué la consulta anterior no sirvió (vacío en el primer intento)
   */
  Optional<Traduccion> traducir(
      String pregunta, ContextoNegocio contexto, List<String> erroresPrevios);

  /** Lo que el prompt necesita saber del negocio: la fecha de hoy y los nombres de servicios. */
  record ContextoNegocio(LocalDate hoy, List<String> servicios) {}

  /**
   * @param sinRespuesta la pregunta no se puede contestar con las vistas
   * @param sql la consulta (vacía si {@code sinRespuesta})
   * @param titulo lo que se muestra encima del resultado
   * @param motivo por qué no se puede contestar (solo si {@code sinRespuesta})
   */
  record Traduccion(boolean sinRespuesta, String sql, String titulo, String motivo) {}
}
