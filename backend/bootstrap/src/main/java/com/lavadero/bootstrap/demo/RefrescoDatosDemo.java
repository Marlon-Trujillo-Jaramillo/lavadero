package com.lavadero.bootstrap.demo;

import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import com.lavadero.messaging.ActividadReciente;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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

  private final JdbcTemplate jdbc;
  private final TransactionTemplate transaccion;
  private final PasswordEncoder codificador;
  private final Clock reloj;
  private final GeneradorDatosDemo generador;
  private final EscritorDatosDemo escritor;
  private final ActividadReciente actividad;
  private final List<DemoDefinicion> demos;
  private final Duration edadMaxima;
  // Lo que se sabe de la base sin consultarla: la marca de cada demo (por slug) y cuando se reviso
  // por ultima vez con exito.
  private final Map<String, Instant> marcas = new ConcurrentHashMap<>();
  private volatile Instant ultimaRevision;

  // Constructor de Spring: el demo del lavadero (claves lavadero.demo.*) y el de la barberia
  // (lavadero.demo.barberia.*).
  @Autowired
  public RefrescoDatosDemo(
      JdbcTemplate jdbc,
      PlatformTransactionManager transacciones,
      PasswordEncoder codificador,
      Clock reloj,
      GeneradorDatosDemo generador,
      EscritorDatosDemo escritor,
      ActividadReciente actividad,
      @Value("${lavadero.demo.slug:demo}") String slug,
      @Value("${lavadero.demo.admin-email:demo@lavadero.app}") String correoAdmin,
      @Value("${lavadero.demo.admin-password:}") String claveAdmin,
      @Value("${lavadero.demo.barberia.slug:demo-barberia}") String slugBarberia,
      @Value("${lavadero.demo.barberia.admin-email:demo@barberia.app}") String correoBarberia,
      @Value("${lavadero.demo.barberia.admin-password:}") String claveBarberia,
      @Value("${lavadero.demo.max-edad-horas:6}") long edadMaximaHoras) {
    this(
        jdbc,
        transacciones,
        codificador,
        reloj,
        generador,
        escritor,
        actividad,
        List.of(
            DemoDefinicion.lavadero(slug, correoAdmin, claveAdmin),
            DemoDefinicion.barberia(slugBarberia, correoBarberia, claveBarberia)),
        edadMaximaHoras);
  }

  // Solo el demo del lavadero.
  public RefrescoDatosDemo(
      JdbcTemplate jdbc,
      PlatformTransactionManager transacciones,
      PasswordEncoder codificador,
      Clock reloj,
      GeneradorDatosDemo generador,
      EscritorDatosDemo escritor,
      ActividadReciente actividad,
      String slug,
      String correoAdmin,
      String claveAdmin,
      long edadMaximaHoras) {
    this(
        jdbc,
        transacciones,
        codificador,
        reloj,
        generador,
        escritor,
        actividad,
        List.of(DemoDefinicion.lavadero(slug, correoAdmin, claveAdmin)),
        edadMaximaHoras);
  }

  public RefrescoDatosDemo(
      JdbcTemplate jdbc,
      PlatformTransactionManager transacciones,
      PasswordEncoder codificador,
      Clock reloj,
      GeneradorDatosDemo generador,
      EscritorDatosDemo escritor,
      ActividadReciente actividad,
      List<DemoDefinicion> demos,
      long edadMaximaHoras) {
    this.jdbc = jdbc;
    this.transaccion = new TransactionTemplate(transacciones);
    this.codificador = codificador;
    this.reloj = reloj;
    this.generador = generador;
    this.escritor = escritor;
    this.actividad = actividad;
    this.demos = demos;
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
    Instant ahora = reloj.instant();
    if (!haceFaltaRevisar(ahora)) {
      return;
    }
    boolean completa = true;
    // Cada demo va en su propia transaccion y su propio try: si uno falla, el otro sigue.
    for (DemoDefinicion demo : demos) {
      try {
        if (refrescar(demo)) {
          LOG.info("Datos del demo regenerados para el tenant '{}'", demo.slug());
        }
      } catch (RuntimeException e) {
        // Un fallo del demo nunca debe tumbar el servicio.
        LOG.error("No se pudieron regenerar los datos del demo '{}'", demo.slug(), e);
        completa = false;
      }
    }
    ultimaRevision = completa ? ahora : null;
  }

  // Sin visitas y con los datos vigentes no hay nada que corregir, y consultar despertaria la base
  // (spec 034).
  private boolean haceFaltaRevisar(Instant ahora) {
    return ultimaRevision == null
        || actividad.huboDesde(ultimaRevision)
        || demos.stream().anyMatch(d -> desactualizado(marcas.get(d.slug()), ahora, edadMaxima));
  }

  // Devuelve true si regeneró algun demo.
  public boolean refrescarSiHaceFalta() {
    boolean alguno = false;
    for (DemoDefinicion demo : demos) {
      alguno |= refrescar(demo);
    }
    return alguno;
  }

  // Todo ocurre en una sola transaccion con un bloqueo asesor (uno por demo), asi que dos
  // instancias no se pisan y una falla a medias no deja datos a medio borrar.
  private boolean refrescar(DemoDefinicion demo) {
    Boolean regenerado =
        transaccion.execute(
            status -> {
              jdbc.execute("select pg_advisory_xact_lock(" + demo.claveBloqueo() + ")");
              UUID tenantId = asegurarTenant(demo);
              fijarTenant(tenantId);
              ContextoDemo ctx = asegurarBase(demo, tenantId);
              escritor.asegurarFacturacion(ctx, demo.razonSocial());
              Instant ahora = reloj.instant();
              Instant marca = marcaDeGeneracion(tenantId);
              if (!desactualizado(marca, ahora, edadMaxima)) {
                marcas.put(demo.slug(), marca);
                return false;
              }
              DatosDemo datos = generador.generar(ctx, demo.catalogo());
              String hash = codificador.encode(UUID.randomUUID().toString());
              escritor.reemplazar(ctx, datos, hash, demo.razonSocial(), demo.vertical());
              return true;
            });
    if (Boolean.TRUE.equals(regenerado)) {
      marcas.put(demo.slug(), reloj.instant());
      return true;
    }
    return false;
  }

  public Instant marca() {
    return transaccion.execute(
        status -> {
          UUID tenantId = asegurarTenant(demos.get(0));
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

  private UUID asegurarTenant(DemoDefinicion demo) {
    List<UUID> existentes =
        jdbc.queryForList("select id from tenant where slug = ?", UUID.class, demo.slug());
    if (!existentes.isEmpty()) {
      return existentes.get(0);
    }
    UUID id =
        UUID.nameUUIDFromBytes(("demo-tenant:" + demo.slug()).getBytes(StandardCharsets.UTF_8));
    jdbc.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion,"
            + " vertical) values (?, ?, ?, ?, 'ACTIVO', ?, now(), ?)",
        id,
        demo.nombre(),
        "BARBERIA".equals(demo.vertical()) ? "900000001-0" : "900000000-0",
        demo.slug(),
        PLAN_STARTER,
        demo.vertical());
    return id;
  }

  // Con el tenant ya fijado (RLS): sucursal, admin y empleado, creados solo si faltan.
  private ContextoDemo asegurarBase(DemoDefinicion demo, UUID tenantId) {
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
      capacidad = demo.capacidadInicial();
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
    asegurarUsuario(
        demo, tenantId, demo.adminEmail(), "Administrador Demo", "ADMIN_TENANT", null, true);
    // Cada empleado de la definicion se crea si falta; el primero (por correo) firma las
    // incidencias.
    // Spec 022: el porcentaje del demo se fija solo si sigue en 0, para no pisar el que el
    // visitante cambie desde el panel.
    List<DatosDemo.EmpleadoContexto> empleados = new ArrayList<>();
    for (DemoDefinicion.Empleado e : demo.empleados()) {
      UUID id =
          asegurarUsuario(demo, tenantId, e.email(), e.nombre(), "EMPLEADO", sucursalId, false);
      jdbc.update(
          "update usuario set comision_porcentaje = ? where id = ? and comision_porcentaje = 0",
          e.comision(),
          id);
      empleados.add(
          new DatosDemo.EmpleadoContexto(
              id,
              jdbc.queryForObject(
                  "select comision_porcentaje from usuario where id = ?", BigDecimal.class, id)));
    }
    UUID empleadoId = primerEmpleado(tenantId);
    return new ContextoDemo(
        tenantId, sucursalId, Math.max(1, capacidad), empleadoId, MONEDA, empleados);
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
      DemoDefinicion demo,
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
      if (restablecerClave && !demo.adminClave().isBlank()) {
        restablecerSiHaceFalta(demo, existente);
      }
      return existente;
    }
    if (demo.adminClave().isBlank()) {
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
        codificador.encode(demo.adminClave()),
        sucursalId);
    jdbc.update("insert into usuario_rol (usuario_id, rol) values (?, ?)", id, rol);
    return id;
  }

  private void restablecerSiHaceFalta(DemoDefinicion demo, UUID usuarioId) {
    Map<String, Object> fila =
        jdbc.queryForMap("select password_hash, estado from usuario where id = ?", usuarioId);
    String hash = (String) fila.get("password_hash");
    boolean claveOk = hash != null && codificador.matches(demo.adminClave(), hash);
    if (claveOk && "ACTIVO".equals(fila.get("estado"))) {
      return;
    }
    jdbc.update(
        "update usuario set password_hash = ?, estado = 'ACTIVO' where id = ?",
        codificador.encode(demo.adminClave()),
        usuarioId);
    LOG.info("Usuario admin del demo restablecido a la clave publica y estado ACTIVO");
  }
}
