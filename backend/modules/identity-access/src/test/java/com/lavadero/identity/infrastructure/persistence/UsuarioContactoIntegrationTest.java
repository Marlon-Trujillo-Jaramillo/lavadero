package com.lavadero.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.identity.IdentityAccessTestApplication;
import com.lavadero.identity.domain.model.Rol;
import com.lavadero.identity.domain.model.TelefonoCelular;
import com.lavadero.identity.domain.model.Usuario;
import com.lavadero.identity.domain.model.UsuarioEstado;
import com.lavadero.identity.domain.repository.UsuarioRepository;
import com.lavadero.tenant.domain.model.Tenant;
import com.lavadero.tenant.domain.repository.TenantRepository;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Celular y consentimiento de WhatsApp contra Postgres real (spec 015, fase 2): se persisten y se
 * leen de vuelta, el CHECK de la migración V27 impide un consentimiento incoherente, y la RLS de
 * `usuario` sigue aislando a los lavaderos con las columnas nuevas.
 */
@SpringBootTest(classes = IdentityAccessTestApplication.class)
@Testcontainers
class UsuarioContactoIntegrationTest {

  private static final UUID PLAN_STARTER_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final Instant ACEPTADO_EN = Instant.parse("2026-11-29T15:00:00Z");

  private static final String SQL_TELEFONO = "select telefono from usuario where id = ?";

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

  @Autowired private TenantRepository tenantRepository;
  @Autowired private UsuarioRepository usuarioRepository;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PlatformTransactionManager transactionManager;

  @Test
  void elCelularYElConsentimientoSePersistenYSeLeenDeVuelta() {
    UUID tenant = crearTenant();
    Usuario ana = clienteDe(tenant);
    ana.actualizarContacto("300 123 4567", true, ACEPTADO_EN);
    comoTenant(tenant, () -> usuarioRepository.save(ana));

    Usuario leida = comoTenant(tenant, () -> usuarioRepository.findById(ana.getId())).orElseThrow();

    assertThat(leida.getTelefono()).map(TelefonoCelular::valor).contains("3001234567");
    assertThat(leida.isAceptaWhatsapp()).isTrue();
    assertThat(leida.getAceptaWhatsappEn()).contains(ACEPTADO_EN);
  }

  @Test
  void retirarElConsentimientoSePersisteLimpiandoLaFecha() {
    UUID tenant = crearTenant();
    Usuario ana = clienteDe(tenant);
    ana.actualizarContacto("3001234567", true, ACEPTADO_EN);
    comoTenant(tenant, () -> usuarioRepository.save(ana));

    Usuario guardada = comoTenant(tenant, () -> usuarioRepository.findById(ana.getId())).get();
    guardada.actualizarContacto("3001234567", false, ACEPTADO_EN.plusSeconds(60));
    comoTenant(tenant, () -> usuarioRepository.save(guardada));

    Usuario leida = comoTenant(tenant, () -> usuarioRepository.findById(ana.getId())).get();
    assertThat(leida.isAceptaWhatsapp()).isFalse();
    assertThat(leida.getAceptaWhatsappEn()).isEmpty();
    assertThat(leida.getTelefono()).map(TelefonoCelular::valor).contains("3001234567");
  }

  @Test
  void unUsuarioNuevoNaceSinCelularNiConsentimiento() {
    UUID tenant = crearTenant();
    Usuario ana = clienteDe(tenant);
    comoTenant(tenant, () -> usuarioRepository.save(ana));

    Usuario leida = comoTenant(tenant, () -> usuarioRepository.findById(ana.getId())).get();

    assertThat(leida.getTelefono()).isEmpty();
    assertThat(leida.isAceptaWhatsapp()).isFalse();
    assertThat(leida.getAceptaWhatsappEn()).isEmpty();
  }

  @Test
  void laBaseRechazaUnConsentimientoSinCelularOSinFecha() {
    UUID tenant = crearTenant();
    Usuario ana = clienteDe(tenant);
    comoTenant(tenant, () -> usuarioRepository.save(ana));

    String sinCelular = "update usuario set acepta_whatsapp = true where id = ?";
    String sinFecha =
        "update usuario set acepta_whatsapp = true, telefono = '3001234567' where id = ?";

    assertThatThrownBy(() -> actualizar(tenant, sinCelular, ana.getId()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> actualizar(tenant, sinFecha, ana.getId()))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void elCelularYElConsentimientoDeUnLavaderoSonInvisiblesParaOtro() {
    UUID tenantA = crearTenant();
    UUID tenantB = crearTenant();
    Usuario anaA = clienteDe(tenantA);
    anaA.actualizarContacto("3001234567", true, ACEPTADO_EN);
    comoTenant(tenantA, () -> usuarioRepository.save(anaA));

    assertThat(comoTenant(tenantB, () -> usuarioRepository.findById(anaA.getId()))).isEmpty();
    // Ni siquiera por SQL directo: la RLS filtra las columnas nuevas igual que el resto de la fila.
    assertThat(telefonosVistosPor(tenantB, anaA.getId())).isEmpty();
    // Y B tampoco puede modificar el consentimiento de A.
    String retirar =
        "update usuario set acepta_whatsapp = false, acepta_whatsapp_en = null where id = ?";
    assertThat(actualizar(tenantB, retirar, anaA.getId())).isZero();
    Usuario sigueIgual = comoTenant(tenantA, () -> usuarioRepository.findById(anaA.getId())).get();
    assertThat(sigueIgual.isAceptaWhatsapp()).isTrue();
  }

  @Test
  void usuarioSigueConRlsForzadaYSuPoliticaDeAislamiento() {
    Boolean forzada =
        jdbcTemplate.queryForObject(
            "select relrowsecurity and relforcerowsecurity from pg_class where relname = 'usuario'",
            Boolean.class);
    Integer politicas =
        jdbcTemplate.queryForObject(
            "select count(*) from pg_policies where tablename = 'usuario' "
                + "and policyname = 'tenant_isolation'",
            Integer.class);

    assertThat(forzada).isTrue();
    assertThat(politicas).isEqualTo(1);
  }

  private static Usuario clienteDe(UUID tenantId) {
    return new Usuario(
        UUID.randomUUID(),
        tenantId,
        "cliente-" + UUID.randomUUID() + "@correo.com",
        "Ana Pérez",
        "hash",
        EnumSet.of(Rol.CLIENTE),
        false,
        UsuarioEstado.ACTIVO,
        null);
  }

  private UUID crearTenant() {
    String slug = "lavadero-" + UUID.randomUUID().toString().substring(0, 8);
    Tenant tenant = Tenant.nuevo("Lavadero", "NIT-" + UUID.randomUUID(), slug, PLAN_STARTER_ID);
    tenantRepository.save(tenant);
    return tenant.getId();
  }

  private List<String> telefonosVistosPor(UUID tenantId, UUID usuarioId) {
    return comoTenant(
        tenantId, () -> jdbcTemplate.queryForList(SQL_TELEFONO, String.class, usuarioId));
  }

  private int actualizar(UUID tenantId, String sql, Object... argumentos) {
    return comoTenant(tenantId, () -> jdbcTemplate.update(sql, argumentos));
  }

  private <T> T comoTenant(UUID tenantId, Supplier<T> accion) {
    return new TransactionTemplate(transactionManager)
        .execute(
            status -> {
              jdbcTemplate.queryForObject(
                  "SELECT set_config('app.current_tenant_id', ?, true)",
                  String.class,
                  tenantId.toString());
              return accion.get();
            });
  }
}
