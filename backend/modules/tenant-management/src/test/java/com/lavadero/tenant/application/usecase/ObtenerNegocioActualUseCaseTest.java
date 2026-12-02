package com.lavadero.tenant.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.domain.model.Tenant;
import com.lavadero.tenant.domain.model.Vertical;
import com.lavadero.tenant.domain.repository.TenantRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ObtenerNegocioActualUseCaseTest {

  private final TenantRepository repositorio = mock(TenantRepository.class);
  private final ObtenerNegocioActualUseCase useCase = new ObtenerNegocioActualUseCase(repositorio);

  @AfterEach
  void limpiar() {
    TenantContext.clear();
  }

  @Test
  void devuelveElNegocioDelUsuarioConSuVertical() {
    Tenant barberia =
        Tenant.nuevo("Barbería", "900-1", "barberia-uno", UUID.randomUUID(), Vertical.BARBERIA);
    when(repositorio.findById(barberia.getId())).thenReturn(Optional.of(barberia));
    TenantContext.set(barberia.getId());

    TenantResumenDto dto = useCase.execute(null);

    assertThat(dto.slug()).isEqualTo("barberia-uno");
    assertThat(dto.vertical()).isEqualTo("BARBERIA");
  }

  @Test
  void sinNegocioEnElContextoEsNoEncontrado() {
    assertThatThrownBy(() -> useCase.execute(null)).isInstanceOf(NotFoundException.class);
  }
}
