package com.lavadero.bootstrap.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.lavadero.messaging.ActividadReciente;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ActividadFilterTest {

  private final ActividadReciente actividad = mock(ActividadReciente.class);

  private void pedir(String ruta) throws Exception {
    new ActividadFilter(actividad)
        .doFilter(
            new MockHttpServletRequest("GET", ruta),
            new MockHttpServletResponse(),
            new MockFilterChain());
  }

  @Test
  void unaPeticionALaApiCuentaComoActividad() throws Exception {
    pedir("/api/v1/reservas");
    verify(actividad).registrar();
  }

  @Test
  void elPingDeSaludNoCuenta() throws Exception {
    pedir("/actuator/health");
    verifyNoInteractions(actividad);
  }
}
