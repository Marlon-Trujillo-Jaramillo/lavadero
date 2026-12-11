package com.lavadero.assistant.application.port;

import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FotoNegocio;
import com.lavadero.shared.security.AlcanceSucursal;
import java.util.Set;

public interface FotosNegocio {

  /**
   * Solo las áreas pedidas (las demás, listas vacías y total 0). Respeta el alcance: falla cerrado.
   */
  FotoNegocio armar(Set<AreaNegocio> areas, AlcanceSucursal alcance);
}
