package com.lavadero.bootstrap.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.lavadero.assistant.application.usecase.RevectorizarConocimientoUseCase;
import com.lavadero.messaging.ActividadReciente;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

// El seed del demo borra y reescribe datos de un tenant: jamas puede existir fuera del perfil
// "demo". Estos tests lo garantizan de dos maneras: cada componente del paquete declara el perfil,
// y un contexto Spring real sin ese perfil no crea ninguno.
class ProteccionPerfilDemoTest {

  @Configuration
  @ComponentScan("com.lavadero.bootstrap.demo")
  static class EscaneoDelPaqueteDemo {}

  private ApplicationContextRunner contexto() {
    return new ApplicationContextRunner()
        .withUserConfiguration(EscaneoDelPaqueteDemo.class)
        .withBean(Clock.class, Clock::systemUTC)
        .withBean(JdbcTemplate.class, () -> new JdbcTemplate(mock(DataSource.class)))
        .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
        .withBean(ActividadReciente.class, () -> mock(ActividadReciente.class))
        .withBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class))
        .withBean(
            RevectorizarConocimientoUseCase.class,
            () -> mock(RevectorizarConocimientoUseCase.class));
  }

  @Test
  void todoComponenteDelPaqueteDemoExigeElPerfilDemo() {
    // El entorno activa el perfil solo para que el escaner "vea" las clases; la prueba es que
    // cada una lo exija.
    var entorno = new org.springframework.mock.env.MockEnvironment();
    entorno.setActiveProfiles("demo");
    entorno.setProperty("lavadero.demo.refresco-habilitado", "true");
    var escaner = new ClassPathScanningCandidateComponentProvider(false, entorno);
    escaner.addIncludeFilter(
        new AnnotationTypeFilter(org.springframework.stereotype.Component.class));
    escaner.addIncludeFilter(new AnnotationTypeFilter(Configuration.class));
    List<BeanDefinition> candidatos =
        escaner.findCandidateComponents("com.lavadero.bootstrap.demo").stream()
            .filter(d -> d.getBeanClassName() != null)
            .filter(d -> !d.getBeanClassName().contains("Test"))
            .toList();

    assertThat(candidatos)
        .extracting(BeanDefinition::getBeanClassName)
        .contains(
            GeneradorDatosDemo.class.getName(),
            EscritorDatosDemo.class.getName(),
            RefrescoDatosDemo.class.getName());
    for (BeanDefinition definicion : candidatos) {
      Class<?> clase = cargar(definicion.getBeanClassName());
      Profile perfil = clase.getAnnotation(Profile.class);
      assertThat(perfil).as("%s debe llevar @Profile(\"demo\")", clase.getSimpleName()).isNotNull();
      assertThat(perfil.value()).containsExactly("demo");
      assertThat(Modifier.isPublic(clase.getModifiers())).isTrue();
    }
  }

  @Test
  void sinElPerfilDemoNoSeCreaNingunBean() {
    contexto()
        .run(
            ctx -> {
              assertThat(ctx).doesNotHaveBean(GeneradorDatosDemo.class);
              assertThat(ctx).doesNotHaveBean(EscritorDatosDemo.class);
              assertThat(ctx).doesNotHaveBean(RefrescoDatosDemo.class);
            });
  }

  @Test
  void conOtroPerfilTampocoSeCrea() {
    contexto()
        .withInitializer(c -> c.getEnvironment().setActiveProfiles("dev"))
        .withPropertyValues("lavadero.demo.refresco-habilitado=true")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(RefrescoDatosDemo.class));
  }

  @Test
  void conElPerfilDemoPeroSinLaBanderaElRefrescoNoSeCrea() {
    contexto()
        .withInitializer(c -> c.getEnvironment().setActiveProfiles("demo"))
        .run(
            ctx -> {
              assertThat(ctx).hasSingleBean(GeneradorDatosDemo.class);
              assertThat(ctx).doesNotHaveBean(RefrescoDatosDemo.class);
            });
  }

  @Test
  void conElPerfilDemoYLaBanderaElRefrescoSiExiste() {
    contexto()
        .withInitializer(c -> c.getEnvironment().setActiveProfiles("demo"))
        .withPropertyValues("lavadero.demo.refresco-habilitado=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(RefrescoDatosDemo.class));
  }

  private static Class<?> cargar(String nombre) {
    try {
      return Class.forName(nombre);
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }
}
