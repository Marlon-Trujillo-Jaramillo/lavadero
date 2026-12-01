package com.lavadero.assistant.infrastructure.ia;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Spring tiene que poder crear el adaptador por sí mismo (hay dos constructores: el de producción y
 * el de pruebas). Las pruebas unitarias lo construyen a mano y no lo detectan; en el demo, con
 * inicialización perezosa, el fallo solo aparecía al primer mensaje.
 */
class ModeloCompatibleOpenAiWiringTest {

  @Test
  void springCreaElAdaptadorConSusPropiedades() {
    new ApplicationContextRunner()
        .withBean(ObjectMapper.class)
        .withUserConfiguration(ModeloCompatibleOpenAi.class)
        .withPropertyValues("lavadero.asistente.ia.api-key=")
        .run(
            contexto -> {
              assertThat(contexto).hasNotFailed();
              assertThat(contexto).hasSingleBean(ModeloCompatibleOpenAi.class);
              assertThat(contexto.getBean(AsistenteIaProperties.class).configurada()).isFalse();
            });
  }
}
