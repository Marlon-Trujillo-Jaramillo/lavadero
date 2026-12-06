package com.lavadero.identity.domain.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Porcentaje de comisión de cada empleado ({@code usuario.comision_porcentaje}, spec 022). Va
 * aparte del agregado {@code Usuario} porque solo lo usan el panel y la agenda; RLS acota todo al
 * tenant actual.
 */
public interface ComisionEmpleadoRepository {

  Map<UUID, BigDecimal> porcentajes(Collection<UUID> empleadoIds);

  void guardar(UUID empleadoId, BigDecimal porcentaje);
}
