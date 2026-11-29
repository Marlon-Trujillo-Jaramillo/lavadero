package com.lavadero.identity.interfaces.rest.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** El formato del celular lo valida el dominio; el DTO solo acota tamaño y exige el booleano. */
class ActualizarContactoRequestTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  private static Set<String> camposInvalidos(Object request) {
    return VALIDATOR.validate(request).stream()
        .map(ConstraintViolation::getPropertyPath)
        .map(Object::toString)
        .collect(Collectors.toSet());
  }

  @Test
  void unaSolicitudCorrectaPasa() {
    assertThat(camposInvalidos(new ActualizarContactoRequest("300 123 4567", true))).isEmpty();
    assertThat(camposInvalidos(new ActualizarContactoRequest(null, false))).isEmpty();
  }

  @Test
  void rechazaUnTextoDeCelularEnorme() {
    String enorme = "3".repeat(LimitesCampos.TELEFONO_MAX + 1);
    assertThat(camposInvalidos(new ActualizarContactoRequest(enorme, true)))
        .containsExactly("telefono");
  }

  @Test
  void exigeSaberSiAcepta() {
    assertThat(camposInvalidos(new ActualizarContactoRequest("3001234567", null)))
        .containsExactly("aceptaWhatsapp");
  }
}
