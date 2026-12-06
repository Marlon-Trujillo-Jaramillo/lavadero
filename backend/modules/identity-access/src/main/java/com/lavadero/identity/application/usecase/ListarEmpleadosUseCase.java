package com.lavadero.identity.application.usecase;

import com.lavadero.identity.application.dto.EmpleadoDto;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.repository.ComisionEmpleadoRepository;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista los empleados del tenant actual, para la pantalla de administración de staff. Un
 * ADMIN_SUCURSAL solo ve los de su sucursal.
 */
@Service
public class ListarEmpleadosUseCase implements UseCase<AlcanceSucursal, List<EmpleadoDto>> {

  private final UsuarioRepository usuarioRepository;
  private final ComisionEmpleadoRepository comisionRepository;

  public ListarEmpleadosUseCase(
      UsuarioRepository usuarioRepository, ComisionEmpleadoRepository comisionRepository) {
    this.usuarioRepository = usuarioRepository;
    this.comisionRepository = comisionRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public List<EmpleadoDto> execute(AlcanceSucursal alcance) {
    List<Usuario> empleados =
        usuarioRepository.findEmpleadosDelTenantActual(alcance.resolverFiltro(null));
    Map<UUID, BigDecimal> porcentajes =
        comisionRepository.porcentajes(empleados.stream().map(Usuario::getId).toList());
    return empleados.stream()
        .map(
            u ->
                new EmpleadoDto(
                    u.getId(),
                    u.getEmail(),
                    u.getNombre(),
                    u.getSucursalId().orElse(null),
                    u.getEstado().name(),
                    porcentajes.getOrDefault(u.getId(), BigDecimal.ZERO)))
        .toList();
  }
}
