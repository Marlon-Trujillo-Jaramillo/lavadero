package com.lavadero.identity.application.usecase;

import com.lavadero.identity.application.command.CambiarComisionCommand;
import com.lavadero.identity.application.dto.EmpleadoDto;
import com.lavadero.identity.domain.model.Rol;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.repository.ComisionEmpleadoRepository;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cambia el porcentaje de comisión de un empleado (0–100, dos decimales). Solo afecta servicios que
 * se completen desde ahora: los ya completados tienen el suyo congelado (spec 022). Un
 * ADMIN_SUCURSAL solo cambia los de su sucursal.
 */
@Service
public class CambiarComisionEmpleadoUseCase
    implements UseCase<CambiarComisionCommand, EmpleadoDto> {

  private static final BigDecimal CIEN = new BigDecimal("100");

  private final UsuarioRepository usuarioRepository;
  private final ComisionEmpleadoRepository comisionRepository;

  public CambiarComisionEmpleadoUseCase(
      UsuarioRepository usuarioRepository, ComisionEmpleadoRepository comisionRepository) {
    this.usuarioRepository = usuarioRepository;
    this.comisionRepository = comisionRepository;
  }

  @Override
  @Transactional
  public EmpleadoDto execute(CambiarComisionCommand input) {
    BigDecimal porcentaje = input.porcentaje();
    if (porcentaje == null || porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0) {
      throw new ValidationException("El porcentaje de comisión debe estar entre 0 y 100");
    }
    porcentaje = porcentaje.setScale(2, RoundingMode.HALF_UP);
    Usuario empleado =
        usuarioRepository
            .findById(input.empleadoId())
            .filter(u -> u.tieneRol(Rol.EMPLEADO))
            .orElseThrow(() -> NotFoundException.de("Empleado", input.empleadoId()));
    input.alcance().verificar(empleado.getSucursalId().orElse(null));
    comisionRepository.guardar(empleado.getId(), porcentaje);
    return new EmpleadoDto(
        empleado.getId(),
        empleado.getEmail(),
        empleado.getNombre(),
        empleado.getSucursalId().orElse(null),
        empleado.getEstado().name(),
        porcentaje);
  }
}
