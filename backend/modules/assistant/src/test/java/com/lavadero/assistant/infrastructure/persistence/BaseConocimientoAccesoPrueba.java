package com.lavadero.assistant.infrastructure.persistence;

import com.lavadero.assistant.domain.repository.BaseConocimientoRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** El adaptador es privado del paquete; las evals lo arman con esto. */
public final class BaseConocimientoAccesoPrueba {

  private BaseConocimientoAccesoPrueba() {}

  public static BaseConocimientoRepository repositorio(JdbcTemplate jdbc) {
    return new BaseConocimientoRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc));
  }
}
