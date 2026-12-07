package com.lavadero.scheduling.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.scheduling.SchedulingTestApplication;
import com.lavadero.scheduling.domain.model.ContactoAvisos;
import com.lavadero.scheduling.domain.repository.ContactoClienteRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * El contacto que ve la agenda del staff (spec 015, fase 2): el nombre siempre, el celular SOLO si
 * el cliente aceptó avisos por WhatsApp, y nunca el de un cliente de otro lavadero.
 */
@SpringBootTest(classes = SchedulingTestApplication.class)
@Testcontainers
class ContactoClienteIntegrationTest {

  private static final String SQL_RETIRAR_CONSENTIMIENTO =
      "update usuario set acepta_whatsapp = false, acepta_whatsapp_en = null where id = ?";

  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(
              DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
          .withDatabaseName("lavadero_test");

  @DynamicPropertySource
  static void datasourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRES::getUsername);
    registry.add("spring.flyway.password", POSTGRES::getPassword);
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", () -> "lavadero_app");
    registry.add("spring.datasource.password", () -> "lavadero_app");
  }

  @Autowired private ContactoClienteRepository contactos;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PlatformTransactionManager transactionManager;

  private RlsTestFixtures fixtures;
  private UUID tenant;

  @BeforeEach
  void setUp() {
    fixtures = new RlsTestFixtures(jdbcTemplate, transactionManager);
    tenant = fixtures.crearTenant("Lavadero Contactos");
  }

  @Test
  void elCelularSoloSaleSiElClienteAceptoLosAvisos() {
    UUID conConsentimiento = cliente(tenant, "Ana Pérez", "3001234567", true);
    UUID sinConsentimiento = cliente(tenant, "Beto Ruiz", "3109876543", false);
    UUID sinCelular = cliente(tenant, "Carla Gil", null, false);

    Map<UUID, ContactoAvisos> resultado =
        enTenant(tenant, List.of(conConsentimiento, sinConsentimiento, sinCelular));

    assertThat(resultado)
        .containsEntry(conConsentimiento, new ContactoAvisos("Ana Pérez", "3001234567"))
        .containsEntry(sinConsentimiento, new ContactoAvisos("Beto Ruiz", null))
        .containsEntry(sinCelular, new ContactoAvisos("Carla Gil", null));
  }

  @Test
  void retirarElConsentimientoOcultaDeNuevoElCelular() {
    UUID cliente = cliente(tenant, "Ana Pérez", "3001234567", true);
    assertThat(enTenant(tenant, List.of(cliente)).get(cliente).telefono()).isEqualTo("3001234567");

    fixtures.comoTenant(tenant, () -> jdbcTemplate.update(SQL_RETIRAR_CONSENTIMIENTO, cliente));

    assertThat(enTenant(tenant, List.of(cliente)).get(cliente).telefono()).isNull();
  }

  @Test
  void unClienteDeOtroLavaderoNoApareceAunqueSePidaSuId() {
    UUID otroTenant = fixtures.crearTenant("Otro Lavadero");
    UUID ajeno = cliente(otroTenant, "Cliente Ajeno", "3001112233", true);
    UUID propio = cliente(tenant, "Cliente Propio", "3004445566", true);

    Map<UUID, ContactoAvisos> resultado = enTenant(tenant, List.of(ajeno, propio));

    assertThat(resultado).containsOnlyKeys(propio);
    assertThat(enTenant(otroTenant, List.of(propio))).isEmpty();
  }

  @Test
  void sinIdsDevuelveVacioSinConsultar() {
    assertThat(enTenant(tenant, List.of())).isEmpty();
  }

  private Map<UUID, ContactoAvisos> enTenant(UUID tenantId, List<UUID> ids) {
    return fixtures.comoTenant(tenantId, () -> contactos.contactosParaAvisos(ids));
  }

  private UUID cliente(UUID tenantId, String nombre, String telefono, boolean aceptaWhatsapp) {
    UUID id = UUID.randomUUID();
    Timestamp aceptadoEn = aceptaWhatsapp ? Timestamp.from(Instant.now()) : null;
    fixtures.comoTenant(
        tenantId,
        () ->
            jdbcTemplate.update(
                "insert into usuario (id, tenant_id, email, nombre, password_hash, estado, "
                    + "telefono, acepta_whatsapp, acepta_whatsapp_en) "
                    + "values (?, ?, ?, ?, 'hash', 'ACTIVO', ?, ?, ?)",
                id,
                tenantId,
                id + "@example.com",
                nombre,
                telefono,
                aceptaWhatsapp,
                aceptadoEn));
    return id;
  }
}
