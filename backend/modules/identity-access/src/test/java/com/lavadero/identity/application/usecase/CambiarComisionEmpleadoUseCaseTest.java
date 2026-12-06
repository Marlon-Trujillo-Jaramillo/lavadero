package com.lavadero.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lavadero.identity.application.command.CambiarComisionCommand;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.repository.ComisionEmpleadoRepository;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.shared.application.exception.ForbiddenException;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CambiarComisionEmpleadoUseCaseTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID SUCURSAL = UUID.randomUUID();

  private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
  private final ComisionEmpleadoRepository comisiones = mock(ComisionEmpleadoRepository.class);
  private final CambiarComisionEmpleadoUseCase useCase =
      new CambiarComisionEmpleadoUseCase(usuarios, comisiones);

  private final Usuario empleado = Usuario.empleado(TENANT, "a@b.co", "Andrés", "hash", SUCURSAL);

  private static AlcanceSucursal adminDe(UUID sucursal) {
    return AlcanceSucursal.de(
        new PrincipalAutenticado(
            UUID.randomUUID(), TENANT, sucursal, Set.of("ADMIN_SUCURSAL"), "j"));
  }

  @Test
  void guarda_el_porcentaje_con_dos_decimales() {
    when(usuarios.findById(empleado.getId())).thenReturn(Optional.of(empleado));

    var dto =
        useCase.execute(
            new CambiarComisionCommand(
                empleado.getId(), new BigDecimal("45.555"), adminDe(SUCURSAL)));

    assertThat(dto.comisionPorcentaje()).isEqualByComparingTo("45.56");
    verify(comisiones).guardar(empleado.getId(), new BigDecimal("45.56"));
  }

  @Test
  void fuera_de_rango_se_rechaza() {
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CambiarComisionCommand(
                        empleado.getId(), new BigDecimal("101"), AlcanceSucursal.todoElTenant())))
        .isInstanceOf(ValidationException.class);
  }

  @Test
  void un_cliente_no_es_empleado_y_responde_404() {
    Usuario cliente = Usuario.cliente(TENANT, "c@b.co", "Cliente", "hash");
    when(usuarios.findById(cliente.getId())).thenReturn(Optional.of(cliente));

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CambiarComisionCommand(
                        cliente.getId(), BigDecimal.TEN, AlcanceSucursal.todoElTenant())))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void admin_de_otra_sucursal_no_puede() {
    when(usuarios.findById(empleado.getId())).thenReturn(Optional.of(empleado));

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CambiarComisionCommand(
                        empleado.getId(), BigDecimal.TEN, adminDe(UUID.randomUUID()))))
        .isInstanceOf(ForbiddenException.class);
    verify(comisiones, never()).guardar(any(), any());
  }
}
