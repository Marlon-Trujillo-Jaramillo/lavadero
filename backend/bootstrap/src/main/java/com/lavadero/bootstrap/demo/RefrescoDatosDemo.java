package com.lavadero.bootstrap.demo;

import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// Mantiene vivos los datos del tenant del demo. Solo existe con el perfil Spring "demo" Y con
// lavadero.demo.refresco-habilitado=true (lo fija application-demo.yml): en cualquier otro
// arranque el bean ni se crea. Corre al arrancar y luego cada lavadero.demo.revision (30 min por
// defecto), porque el servicio de Render no se reinicia solo. Regenera cuando los datos nunca se
// generaron, son de otro dia (America/Bogota) o tienen mas de max-edad-horas horas.
//
// La marca de generacion es insumo.creado_en, que el generador fija en el instante de la
// generacion: asi no hace falta una tabla ni una migracion solo para el demo.
@Component
@Profile("demo")
@ConditionalOnProperty(prefix = "lavadero.demo", name = "refresco-habilitado", havingValue = "true")
public class RefrescoDatosDemo implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(RefrescoDatosDemo.class);

  private static final UUID PLAN_STARTER = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final String MONEDA = "COP";
  private static final long CLAVE_BLOQUEO = 724911L;

  private final JdbcTemplate jdbc;
  private final TransactionTemplate transaccion;
  private final PasswordEncoder codificador;
  private final Clock reloj;
  private final GeneradorDatosDemo generador;
  private final EscritorDatosDemo escritor;
  private final String slug;
  private final String correoAdmin;
  private final String claveAdmin;
  private final Duration edadMaxima;

  public RefrescoDatosDemo(
      JdbcTemplate jdbc,
      PlatformTransactionManager transacciones,
      PasswordEncoder codificador,
      Clock reloj,
      GeneradorDatosDemo generador,
      EscritorDatosDemo escritor,
      @Value("${lavadero.demo.slug:demo}") String slug,
      @Value("${lavadero.demo.admin-email:demo@lavadero.app}") String correoAdmin,
      @Value("${lavadero.demo.admin-password:}") String claveAdmin,
      @Value("${lavadero.demo.max-edad-horas:6}") long edadMaximaHoras) {
    this.jdbc = jdbc;
    this.transaccion = new TransactionTemplate(transacciones);
    this.codificador = codificador;
    this.reloj = reloj;
    this.generador = generador;
    this.escritor = escritor;
    this.slug = slug;
    this.correoAdmin = correoAdmin;
    this.claveAdmin = claveAdmin;
    this.edadMaxima = Duration.ofHours(edadMaximaHoras);
  }

  @Override
  public void run(ApplicationArguments args) {
    revisar();
  }

  @Scheduled(
      initialDelayString = "${lavadero.demo.revision:PT30M}",
      fixedDelayString = "${lavadero.demo.revision:PT30M}")
  public void revisar() {
    try {
      if (refrescarSiHaceFalta()) {
        LOG.info("Datos del demo regenerados para el tenant '{}'", slug);
      }
    } catch (RuntimeException e) {
      // Un fallo del demo nunca debe tumbar el servicio.
      LOG.error("No se pudieron regenerar los datos del demo", e);
    }
  }

  // Devuelve true si regeneró. Todo ocurre en una sola transaccion con un bloqueo asesor, asi que
  // dos instancias no se pisan y una falla a medias no deja datos a medio borrar.
  public boolean refrescarSiHaceFalta() {
    Boolean regenerado =
        transaccion.execute(
            status -> {
              jdbc.execute("select pg_advisory_xact_lock(" + CLAVE_BLOQUEO + ")");
              UUID tenantId = asegurarTenant();
              fijarTenant(tenantId);
              ContextoDemo ctx = asegurarBase(tenantId);
              escritor.asegurarFacturacion(ctx);
              Instant ahora = reloj.instant();
              if (!desactualizado(marcaDeGeneracion(tenantId), ahora, edadMaxima)) {
                return false;
              }
              DatosDemo datos = generador.generar(ctx);
              String hash = codificador.encode(UUID.randomUUID().toString());
              escritor.reemplazar(ctx, datos, hash);
              return true;
            });
    return Boolean.TRUE.equals(regenerado);
  }

  public Instant marca() {
    return transaccion.execute(
        status -> {
          UUID tenantId = asegurarTenant();
          fijarTenant(tenantId);
          return marcaDeGeneracion(tenantId);
        });
  }

  static boolean desactualizado(Instant marca, Instant ahora, Duration edadMaxima) {
    if (marca == null) {
      return true;
    }
    LocalDate diaMarca = marca.atZone(GeneradorDatosDemo.ZONA).toLocalDate();
    LocalDate diaAhora = ahora.atZone(GeneradorDatosDemo.ZONA).toLocalDate();
    return !diaMarca.equals(diaAhora) || Duration.between(marca, ahora).compareTo(edadMaxima) > 0;
  }

  private Instant marcaDeGeneracion(UUID tenantId) {
    java.sql.Timestamp marca =
        jdbc.queryForObject(
            "select max(creado_en) from insumo where tenant_id = ?",
            java.sql.Timestamp.class,
            tenantId);
    return marca == null ? null : marca.toInstant();
  }

  private void fijarTenant(UUID tenantId) {
    jdbc.queryForObject(
        "select set_config('app.current_tenant_id', ?, true)", String.class, tenantId.toString());
  }

  private UUID asegurarTenant() {
    List<UUID> existentes =
        jdbc.queryForList("select id from tenant where slug = ?", UUID.class, slug);
    if (!existentes.isEmpty()) {
      return existentes.get(0);
    }
    UUID id = UUID.nameUUIDFromBytes(("demo-tenant:" + slug).getBytes(StandardCharsets.UTF_8));
    jdbc.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion)"
            + " values (?, 'Lavadero Demo', '900000000-0', ?, 'ACTIVO', ?, now())",
        id,
        slug,
        PLAN_STARTER);
    return id;
  }

  // Con el tenant ya fijado (RLS): sucursal, admin y empleado, creados solo si faltan.
  private ContextoDemo asegurarBase(UUID tenantId) {
    UUID sucursalId;
    int capacidad;
    List<UUID> sucursales =
        jdbc.queryForList(
            "select id from sucursal where tenant_id = ? order by nombre limit 1",
            UUID.class,
            tenantId);
    if (sucursales.isEmpty()) {
      sucursalId =
          UUID.nameUUIDFromBytes(("demo-sucursal:" + tenantId).getBytes(StandardCharsets.UTF_8));
      capacidad = 2;
      jdbc.update(
          "insert into sucursal (id, tenant_id, nombre, direccion, capacidad_simultanea)"
              + " values (?, ?, 'Sede Principal', 'Calle 45 # 23-10, Bogotá', ?)",
          sucursalId,
          tenantId,
          capacidad);
    } else {
      sucursalId = sucursales.get(0);
      capacidad =
          jdbc.queryForObject(
              "select capacidad_simultanea from sucursal where id = ?", Integer.class, sucursalId);
    }
    asegurarUsuario(tenantId, correoAdmin, "Administrador Demo", "ADMIN_TENANT", null, true);
    UUID empleadoId = primerEmpleado(tenantId);
    if (empleadoId == null) {
      empleadoId =
          asegurarUsuario(
              tenantId, "empleado@lavadero.app", "Empleado Demo", "EMPLEADO", sucursalId, false);
    }
    return new ContextoDemo(tenantId, sucursalId, Math.max(1, capacidad), empleadoId, MONEDA);
  }

  private UUID primerEmpleado(UUID tenantId) {
    List<UUID> ids =
        jdbc.queryForList(
            "select u.id from usuario u join usuario_rol r on r.usuario_id = u.id"
                + " where u.tenant_id = ? and r.rol = 'EMPLEADO' order by u.email limit 1",
            UUID.class,
            tenantId);
    return ids.isEmpty() ? null : ids.get(0);
  }

  // Con restablecerClave, un usuario que ya existe vuelve a la clave publica del demo y a ACTIVO si
  // alguien la cambio o lo bloqueo: la pantalla de login del demo muestra esa clave, asi que el
  // demo debe poder entrar siempre.
  private UUID asegurarUsuario(
      UUID tenantId,
      String correo,
      String nombre,
      String rol,
      UUID sucursalId,
      boolean restablecerClave) {
    List<UUID> ids =
        jdbc.queryForList(
            "select id from usuario where tenant_id = ? and email = ?",
            UUID.class,
            tenantId,
            correo);
    if (!ids.isEmpty()) {
      UUID existente = ids.get(0);
      if (restablecerClave && !claveAdmin.isBlank()) {
        restablecerSiHaceFalta(existente);
      }
      return existente;
    }
    if (claveAdmin.isBlank()) {
      throw new IllegalStateException(
          "Falta lavadero.demo.admin-password para crear el usuario " + correo);
    }
    UUID id =
        UUID.nameUUIDFromBytes(
            ("demo-usuario:" + tenantId + ":" + correo).getBytes(StandardCharsets.UTF_8));
    jdbc.update(
        "insert into usuario (id, tenant_id, email, nombre, password_hash, estado, sucursal_id)"
            + " values (?, ?, ?, ?, ?, 'ACTIVO', ?)",
        id,
        tenantId,
        correo,
        nombre,
        codificador.encode(claveAdmin),
        sucursalId);
    jdbc.update("insert into usuario_rol (usuario_id, rol) values (?, ?)", id, rol);
    return id;
  }

  private void restablecerSiHaceFalta(UUID usuarioId) {
    Map<String, Object> fila =
        jdbc.queryForMap("select password_hash, estado from usuario where id = ?", usuarioId);
    String hash = (String) fila.get("password_hash");
    boolean claveOk = hash != null && codificador.matches(claveAdmin, hash);
    if (claveOk && "ACTIVO".equals(fila.get("estado"))) {
      return;
    }
    jdbc.update(
        "update usuario set password_hash = ?, estado = 'ACTIVO' where id = ?",
        codificador.encode(claveAdmin),
        usuarioId);
    LOG.info("Usuario admin del demo restablecido a la clave publica y estado ACTIVO");
  }
}
