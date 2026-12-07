package com.lavadero.assistant.infrastructure.persistence;

import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Datos fijos para la spec 030 (RLS del asistente de datos y evals de Text-to-SQL): dos negocios
 * con reservas del 1 de octubre al 12 de diciembre de 2026 y gastos. "Hoy" para las evals es el
 * lunes 7 de diciembre de 2026: antes de esa fecha las reservas están completadas o canceladas;
 * desde esa fecha, pendientes.
 *
 * <p>El generador usa una semilla fija: las mismas filas en cada corrida, así que el SQL de
 * referencia de cada caso de eval da siempre el mismo resultado. Se inserta como superusuario (sin
 * RLS), igual que los demás fixtures.
 *
 * <p>La barbería tiene un servicio "Fade" y el lavadero también: si una consulta de la barbería
 * devuelve algo del lavadero (precios de 6 cifras), se nota.
 */
public final class SemillaDatosNegocio {

  public static final LocalDate HOY = LocalDate.of(2026, 12, 7);
  private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
  private static final LocalDate DESDE = LocalDate.of(2026, 10, 1);
  private static final LocalDate HASTA = LocalDate.of(2026, 12, 12);
  private static final UUID PLAN = UUID.fromString("00000000-0000-0000-0000-000000000001");

  public record Negocio(UUID tenantId, UUID centro, UUID norte) {}

  public record Semilla(Negocio barberia, Negocio lavadero) {}

  private record Servicio(UUID id, String nombre, int precio) {}

  private SemillaDatosNegocio() {}

  public static Semilla sembrar(JdbcTemplate admin) {
    Negocio barberia =
        negocio(
            admin,
            "barberia",
            List.of(
                new Servicio(null, "Fade clásico", 30000),
                new Servicio(null, "Fade con barba", 45000),
                new Servicio(null, "Corte tradicional", 25000),
                new Servicio(null, "Arreglo de barba", 15000),
                new Servicio(null, "Cejas", 8000)),
            List.of("Kevin", "Andrés", "Camilo"),
            4,
            11);
    Negocio lavadero =
        negocio(
            admin,
            "lavadero",
            List.of(
                new Servicio(null, "Lavado sencillo", 120000),
                new Servicio(null, "Fade", 990000),
                new Servicio(null, "Polichado", 350000)),
            List.of("Kevin"),
            3,
            23);
    return new Semilla(barberia, lavadero);
  }

  private static Negocio negocio(
      JdbcTemplate admin,
      String clave,
      List<Servicio> catalogo,
      List<String> empleados,
      int reservasPorDia,
      long semilla) {
    UUID tenant = id(clave);
    admin.update(
        "insert into tenant (id, nombre, nit, slug, estado, subscription_plan_id, fecha_creacion)"
            + " values (?, ?, ?, ?, 'ACTIVO', ?, now())",
        tenant,
        "Negocio " + clave,
        "NIT-" + clave,
        "semilla-" + clave,
        PLAN);
    UUID centro = id(clave + "/sucursal/Centro");
    UUID norte = id(clave + "/sucursal/Norte");
    for (UUID sucursal : List.of(centro, norte)) {
      admin.update(
          "insert into sucursal (id, tenant_id, nombre, capacidad_simultanea) values (?, ?, ?, 2)",
          sucursal,
          tenant,
          sucursal.equals(centro) ? "Centro" : "Norte");
    }
    List<Servicio> servicios = new ArrayList<>();
    for (Servicio s : catalogo) {
      UUID sid = id(clave + "/servicio/" + s.nombre());
      admin.update(
          "insert into servicio (id, tenant_id, nombre, duracion_estimada_minutos, precio, moneda,"
              + " activo) values (?, ?, ?, 40, ?, 'COP', true)",
          sid,
          tenant,
          s.nombre(),
          s.precio());
      servicios.add(new Servicio(sid, s.nombre(), s.precio()));
    }
    UUID cliente = usuario(admin, tenant, clave + "/cliente", "Cliente Secreto");
    List<UUID> personal = new ArrayList<>();
    for (String nombre : empleados) {
      personal.add(usuario(admin, tenant, clave + "/empleado/" + nombre, nombre));
    }

    Random azar = new Random(semilla);
    List<Object[]> reservas = new ArrayList<>();
    int n = 0;
    for (LocalDate dia = DESDE; !dia.isAfter(HASTA); dia = dia.plusDays(1)) {
      int cuantas = reservasPorDia - 1 + azar.nextInt(3);
      for (int i = 0; i < cuantas; i++) {
        Servicio servicio = servicios.get(azar.nextInt(servicios.size()));
        UUID sucursal = azar.nextInt(3) == 0 ? norte : centro;
        LocalTime hora = LocalTime.of(9 + azar.nextInt(10), azar.nextBoolean() ? 0 : 30);
        ZonedDateTime inicio = ZonedDateTime.of(dia, hora, BOGOTA);
        boolean pasada = dia.isBefore(HOY);
        String estado = !pasada ? "PENDIENTE" : azar.nextInt(10) == 0 ? "CANCELADA" : "COMPLETADA";
        UUID empleado = azar.nextInt(8) == 0 ? null : personal.get(azar.nextInt(personal.size()));
        boolean conDescuento = azar.nextInt(6) == 0;
        int precio = conDescuento ? servicio.precio() * 8 / 10 : servicio.precio();
        Object comision = "COMPLETADA".equals(estado) && empleado != null ? 40 : null;
        reservas.add(
            new Object[] {
              id(clave + "/reserva/" + n++),
              tenant,
              sucursal,
              servicio.id(),
              cliente,
              Timestamp.from(inicio.toInstant()),
              Timestamp.from(inicio.plusMinutes(40).toInstant()),
              precio,
              conDescuento ? servicio.precio() : null,
              estado,
              empleado,
              comision
            });
      }
    }
    admin.batchUpdate(
        "insert into reserva (id, tenant_id, sucursal_id, servicio_id, cliente_id,"
            + " fecha_hora_inicio, fecha_hora_fin, duracion_estimada_minutos, precio, precio_lista,"
            + " moneda, estado, empleado_id, comision_porcentaje)"
            + " values (?, ?, ?, ?, ?, ?, ?, 40, ?, ?, 'COP', ?, ?, ?)",
        reservas.stream()
            .map(
                r ->
                    new Object[] {
                      r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7], r[8], r[9], r[10], r[11]
                    })
            .toList());

    List<Object[]> gastos = new ArrayList<>();
    int g = 0;
    for (int mes = 10; mes <= 12; mes++) {
      LocalDate primero = LocalDate.of(2026, mes, 1);
      gastos.add(
          gasto(clave, g++, tenant, centro, primero, "ARRIENDO", "Arriendo Centro", 2_000_000));
      gastos.add(
          gasto(clave, g++, tenant, norte, primero, "ARRIENDO", "Arriendo Norte", 1_500_000));
      gastos.add(
          gasto(
              clave,
              g++,
              tenant,
              null,
              primero.plusDays(14),
              "NOMINA",
              "Nómina quincena",
              3_000_000));
      gastos.add(
          gasto(
              clave,
              g++,
              tenant,
              centro,
              primero.plusDays(9),
              "SERVICIOS_PUBLICOS",
              "Luz y agua",
              350_000 + mes * 1000));
      for (int semana = 0; semana < 4; semana++) {
        LocalDate dia = primero.plusDays(2 + semana * 7L);
        if (dia.isBefore(HOY)) {
          UUID sucursal = semana % 2 == 0 ? centro : norte;
          gastos.add(
              gasto(
                  clave,
                  g++,
                  tenant,
                  sucursal,
                  dia,
                  "INSUMOS",
                  "Cuchillas y talco",
                  80_000 + semana * 5_000 + mes * 100));
        }
      }
    }
    admin.batchUpdate(
        "insert into gasto (id, tenant_id, sucursal_id, fecha, categoria, descripcion, monto,"
            + " moneda, creado_en) values (?, ?, ?, ?, ?, ?, ?, 'COP', now())",
        // Solo gastos ya ocurridos: "este mes" no debe incluir la nómina del 15 de diciembre.
        gastos.stream().filter(fila -> ((Date) fila[3]).toLocalDate().isBefore(HOY)).toList());
    return new Negocio(tenant, centro, norte);
  }

  private static Object[] gasto(
      String clave,
      int n,
      UUID tenant,
      UUID sucursal,
      LocalDate fecha,
      String categoria,
      String descripcion,
      int monto) {
    return new Object[] {
      id(clave + "/gasto/" + n),
      tenant,
      sucursal,
      Date.valueOf(fecha),
      categoria,
      descripcion,
      monto
    };
  }

  private static UUID usuario(JdbcTemplate admin, UUID tenant, String clave, String nombre) {
    UUID id = id(clave);
    admin.update(
        "insert into usuario (id, tenant_id, email, nombre, password_hash, estado)"
            + " values (?, ?, ?, ?, 'hash', 'ACTIVO')",
        id,
        tenant,
        clave.replace('/', '.') + "@example.com",
        nombre);
    return id;
  }

  private static UUID id(String clave) {
    return UUID.nameUUIDFromBytes(("semilla-030/" + clave).getBytes(StandardCharsets.UTF_8));
  }
}
