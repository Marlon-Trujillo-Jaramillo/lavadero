package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.ConsultaDatosRechazada;
import com.lavadero.assistant.domain.model.ResultadoConsulta;
import java.util.UUID;

/**
 * Capas 3 a 5 de la spec 030: ejecuta un SQL ya validado como {@code lavadero_ia_lector}, en solo
 * lectura, con límite de tiempo y filas, bajo la RLS del negocio actual y el alcance de sucursal
 * dado; después comprueba que la consulta no cambió el negocio, el alcance ni el rol.
 */
public interface EjecutorConsultasDatos {

  /**
   * @param sucursalId {@code null} = todo el negocio; si no, solo esa sucursal
   * @throws ConsultaDatosRechazada si la base rechaza la consulta (error de sintaxis, tiempo)
   */
  ResultadoConsulta ejecutar(String sql, UUID sucursalId);
}
