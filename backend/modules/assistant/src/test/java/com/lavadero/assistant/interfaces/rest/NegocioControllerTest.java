package com.lavadero.assistant.interfaces.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.lavadero.assistant.application.dto.RespuestaNegocioDto;
import com.lavadero.assistant.application.port.UsoNegocio;
import com.lavadero.assistant.application.usecase.PreguntarNegocioUseCase;
import com.lavadero.assistant.interfaces.rest.dto.PreguntaNegocioRequest;
import com.lavadero.shared.security.PrincipalAutenticado;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;

class NegocioControllerTest {

  private static final PrincipalAutenticado ADMIN =
      new PrincipalAutenticado(
          UUID.randomUUID(), UUID.randomUUID(), null, Set.of("ADMIN_TENANT"), "jti");

  private final PreguntarNegocioUseCase useCase = mock(PreguntarNegocioUseCase.class);
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    when(useCase.execute(any()))
        .thenReturn(
            new RespuestaNegocioDto(
                "Hola", List.of("agenda"), "reglas", false, 2, new UsoNegocio(1, 2, 3)));
    mvc =
        MockMvcBuilders.standaloneSetup(new NegocioController(useCase))
            .setCustomArgumentResolvers(principal())
            .build();
  }

  @AfterEach
  void limpiar() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void respondeSinRechazadasNiUso() throws Exception {
    mvc.perform(
            post("/api/v1/asistente/negocio")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"¿cómo va mañana?\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.texto").value("Hola"))
        .andExpect(jsonPath("$.areas[0]").value("agenda"))
        .andExpect(jsonPath("$.motor").value("reglas"))
        .andExpect(jsonPath("$.fueraDeAlcance").value(false))
        .andExpect(jsonPath("$.rechazadas").doesNotExist())
        .andExpect(jsonPath("$.uso").doesNotExist());
  }

  @Test
  void rechazaUnaPreguntaVacia() throws Exception {
    mvc.perform(
            post("/api/v1/asistente/negocio")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"   \"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void rechazaUnaPreguntaDe301Caracteres() throws Exception {
    mvc.perform(
            post("/api/v1/asistente/negocio")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"" + "a".repeat(301) + "\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void aceptaUnaPreguntaDe300Caracteres() throws Exception {
    mvc.perform(
            post("/api/v1/asistente/negocio")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"" + "a".repeat(300) + "\"}"))
        .andExpect(status().isOk());
  }

  @Test
  void soloLosAdminsPuedenPreguntar() {
    try (var contexto = new AnnotationConfigApplicationContext(Seguridad.class)) {
      NegocioController controller = contexto.getBean(NegocioController.class);
      PreguntaNegocioRequest request = new PreguntaNegocioRequest("¿qué compro?");

      autenticar("EMPLEADO");
      assertThatThrownBy(() -> controller.preguntar(ADMIN, request))
          .isInstanceOf(AccessDeniedException.class);
      autenticar("CLIENTE");
      assertThatThrownBy(() -> controller.preguntar(ADMIN, request))
          .isInstanceOf(AccessDeniedException.class);

      autenticar("ADMIN_SUCURSAL");
      assertThat(controller.preguntar(ADMIN, request).texto()).isEqualTo("Hola");
      autenticar("ADMIN_TENANT");
      assertThat(controller.preguntar(ADMIN, request).texto()).isEqualTo("Hola");
    }
  }

  private static void autenticar(String rol) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                "u", "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
  }

  private static HandlerMethodArgumentResolver principal() {
    return new HandlerMethodArgumentResolver() {
      @Override
      public boolean supportsParameter(org.springframework.core.MethodParameter parametro) {
        return parametro.getParameterType().equals(PrincipalAutenticado.class);
      }

      @Override
      public Object resolveArgument(
          org.springframework.core.MethodParameter parametro,
          org.springframework.web.method.support.ModelAndViewContainer contenedor,
          org.springframework.web.context.request.NativeWebRequest peticion,
          org.springframework.web.bind.support.WebDataBinderFactory fabrica) {
        return ADMIN;
      }
    };
  }

  @Configuration
  @EnableMethodSecurity
  static class Seguridad {
    @Bean
    NegocioController negocioController() {
      PreguntarNegocioUseCase useCase = mock(PreguntarNegocioUseCase.class);
      when(useCase.execute(any()))
          .thenReturn(
              new RespuestaNegocioDto("Hola", List.of(), "reglas", false, 0, UsoNegocio.cero()));
      return new NegocioController(useCase);
    }
  }
}
