package com.lavadero.bootstrap.demo;

import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// Borra y vuelve a escribir los datos de negocio del tenant del demo. NO abre transaccion: quien
// lo llama ya fijo app.current_tenant_id con alcance de transaccion, asi que RLS acota cada
// sentencia al tenant del demo (ademas de que cada DELETE filtra por tenant_id de forma
// explicita). Los usuarios con algun rol distinto de CLIENTE (admin, empleados) nunca se borran.
@Component
@Profile("demo")
public class EscritorDatosDemo {

  private static final String[] BORRADOS = {
    "delete from checklist_item where tenant_id = ?",
    "delete from incidencia where tenant_id = ?",
    "delete from movimiento_inventario where tenant_id = ?",
    "delete from consumo_servicio where tenant_id = ?",
    "delete from stock_insumo where tenant_id = ?",
    // Antes que reserva, vehiculo y servicio: tienen FK a ellos (spec 035).
    "delete from lectura_kilometraje where tenant_id = ?",
    "delete from plan_mantenimiento where tenant_id = ?",
    // Antes que reserva: la factura tiene FK a la reserva que factura.
    "delete from factura where tenant_id = ?",
    "delete from reserva where tenant_id = ?",
    "delete from gasto where tenant_id = ?",
    "delete from promocion where tenant_id = ?",
    "delete from vehiculo where tenant_id = ?",
    "delete from insumo where tenant_id = ?",
    "delete from servicio where tenant_id = ?",
    "delete from usuario u where u.tenant_id = ? and not exists "
        + "(select 1 from usuario_rol r where r.usuario_id = u.id and r.rol <> 'CLIENTE')"
  };

  private final JdbcTemplate jdbc;

  public EscritorDatosDemo(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void reemplazar(ContextoDemo ctx, DatosDemo datos, String hashClientes) {
    reemplazar(ctx, datos, hashClientes, RAZON_SOCIAL_LAVADERO);
  }

  public void reemplazar(
      ContextoDemo ctx, DatosDemo datos, String hashClientes, String razonSocial) {
    reemplazar(ctx, datos, hashClientes, razonSocial, "LAVADERO");
  }

  public void reemplazar(
      ContextoDemo ctx, DatosDemo datos, String hashClientes, String razonSocial, String vertical) {
    for (String borrado : BORRADOS) {
      jdbc.update(borrado, ctx.tenantId());
    }
    insertarCatalogo(ctx, datos);
    insertarClientes(ctx, datos, hashClientes);
    insertarReservas(ctx, datos);
    insertarInventario(ctx, datos);
    insertarGastos(ctx, datos);
    configurarFacturacion(ctx, razonSocial);
    ConocimientoDemo.reemplazar(jdbc, ctx.tenantId(), vertical, Instant.now());
  }

  /**
   * Datos fiscales de ejemplo para que "Facturar" funcione en el demo (con el emisor simulado, que
   * no envía nada a la DIAN). Al regenerar, las facturas se borran y el consecutivo vuelve a 1. NIT
   * y resolución son ficticios.
   */
  private void configurarFacturacion(ContextoDemo ctx, String razonSocial) {
    jdbc.update(
        INSERTAR_DATOS_FISCALES + " do update set siguiente_numero = 1, actualizado_en = now()",
        ctx.tenantId(),
        razonSocial);
  }

  /**
   * Crea los datos fiscales si faltan, sin tocar los existentes. Corre en cada revisión: un demo
   * cuyos datos aún no tocaba regenerar (o anterior a la facturación) también puede facturar.
   */
  public void asegurarFacturacion(ContextoDemo ctx) {
    asegurarFacturacion(ctx, RAZON_SOCIAL_LAVADERO);
  }

  public void asegurarFacturacion(ContextoDemo ctx, String razonSocial) {
    jdbc.update(INSERTAR_DATOS_FISCALES + " do nothing", ctx.tenantId(), razonSocial);
  }

  private static final String RAZON_SOCIAL_LAVADERO = "Lavadero Agua Fresca S.A.S.";

  private static final String INSERTAR_DATOS_FISCALES =
      "insert into datos_fiscales (tenant_id, nit, razon_social, resolucion, prefijo, rango_desde,"
          + " rango_hasta, siguiente_numero, porcentaje_iva, actualizado_en)"
          + " values (?, '900123456-7', ?, '18760000001', 'SETT', 1,"
          + " 5000, 1, 19, now())"
          + " on conflict (tenant_id)";

  private static Timestamp ts(Instant instante) {
    return instante == null ? null : Timestamp.from(instante);
  }

  private void lote(String sql, List<Object[]> filas) {
    if (!filas.isEmpty()) {
      jdbc.batchUpdate(sql, filas);
    }
  }

  private void insertarCatalogo(ContextoDemo ctx, DatosDemo datos) {
    List<Object[]> filas = new ArrayList<>();
    for (var s : datos.servicios()) {
      filas.add(
          new Object[] {
            s.id(),
            ctx.tenantId(),
            s.nombre(),
            s.descripcion(),
            s.minutos(),
            s.precio(),
            ctx.moneda(),
            s.activo()
          });
    }
    lote(
        "insert into servicio (id, tenant_id, nombre, descripcion, duracion_estimada_minutos,"
            + " precio, moneda, activo) values (?, ?, ?, ?, ?, ?, ?, ?)",
        filas);

    List<Object[]> promos = new ArrayList<>();
    for (var p : datos.promociones()) {
      promos.add(
          new Object[] {
            p.id(),
            ctx.tenantId(),
            p.nombre(),
            p.codigo(),
            p.porcentaje(),
            Date.valueOf(p.vigenteDesde()),
            Date.valueOf(p.vigenteHasta()),
            p.usosMaximos(),
            p.usos(),
            ts(p.creadaEn())
          });
    }
    lote(
        "insert into promocion (id, tenant_id, nombre, tipo, codigo, tipo_descuento,"
            + " valor_descuento, vigente_desde, vigente_hasta, usos_maximos, usos, activa,"
            + " creada_en) values (?, ?, ?, 'CUPON', ?, 'PORCENTAJE', ?, ?, ?, ?, ?, true, ?)",
        promos);
  }

  private void insertarClientes(ContextoDemo ctx, DatosDemo datos, String hash) {
    List<Object[]> usuarios = new ArrayList<>();
    List<Object[]> roles = new ArrayList<>();
    for (var c : datos.clientes()) {
      usuarios.add(new Object[] {c.id(), ctx.tenantId(), c.email(), c.nombre(), hash});
      roles.add(new Object[] {c.id()});
    }
    lote(
        "insert into usuario (id, tenant_id, email, nombre, password_hash, estado)"
            + " values (?, ?, ?, ?, ?, 'ACTIVO')",
        usuarios);
    lote("insert into usuario_rol (usuario_id, rol) values (?, 'CLIENTE')", roles);

    List<Object[]> vehiculos = new ArrayList<>();
    for (var v : datos.vehiculos()) {
      vehiculos.add(
          new Object[] {
            v.id(),
            ctx.tenantId(),
            v.clienteId(),
            v.placa(),
            v.tipo(),
            v.marca(),
            v.color(),
            ts(v.creadoEn())
          });
    }
    lote(
        "insert into vehiculo (id, tenant_id, cliente_id, placa, tipo, marca, color, activo,"
            + " creado_en) values (?, ?, ?, ?, ?, ?, ?, true, ?)",
        vehiculos);
  }

  private void insertarReservas(ContextoDemo ctx, DatosDemo datos) {
    var asignaciones = AsignadorEmpleadosDemo.asignar(datos.reservas(), ctx.empleados());
    List<Object[]> reservas = new ArrayList<>();
    for (var r : datos.reservas()) {
      var asignacion = asignaciones.get(r.id());
      reservas.add(
          new Object[] {
            r.id(),
            ctx.tenantId(),
            ctx.sucursalId(),
            r.servicioId(),
            r.clienteId(),
            ts(r.inicio()),
            ts(r.fin()),
            r.minutos(),
            r.precio(),
            ctx.moneda(),
            r.estado(),
            r.vehiculoId(),
            r.placa(),
            r.promocionId(),
            r.precioLista(),
            asignacion == null ? null : asignacion.empleadoId(),
            asignacion == null ? null : asignacion.comisionPorcentaje()
          });
    }
    lote(
        "insert into reserva (id, tenant_id, sucursal_id, servicio_id, cliente_id,"
            + " fecha_hora_inicio, fecha_hora_fin, duracion_estimada_minutos, precio, moneda,"
            + " estado, vehiculo_id, vehiculo_placa, promocion_id, precio_lista, empleado_id,"
            + " comision_porcentaje)"
            + " values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        reservas);

    List<Object[]> items = new ArrayList<>();
    for (var i : datos.checklist()) {
      items.add(
          new Object[] {
            i.id(), ctx.tenantId(), i.reservaId(), i.tipo(), i.completado(), ts(i.completadoEn())
          });
    }
    lote(
        "insert into checklist_item (id, tenant_id, reserva_id, tipo, completado, completado_en)"
            + " values (?, ?, ?, ?, ?, ?)",
        items);

    List<Object[]> incidencias = new ArrayList<>();
    for (var i : datos.incidencias()) {
      incidencias.add(
          new Object[] {
            i.id(),
            ctx.tenantId(),
            ctx.sucursalId(),
            i.reservaId(),
            ctx.empleadoId(),
            i.categoria(),
            i.descripcion(),
            ts(i.creadoEn())
          });
    }
    lote(
        "insert into incidencia (id, tenant_id, sucursal_id, reserva_id,"
            + " reportado_por_usuario_id, categoria, descripcion, creado_en)"
            + " values (?, ?, ?, ?, ?, ?, ?, ?)",
        incidencias);
  }

  private void insertarInventario(ContextoDemo ctx, DatosDemo datos) {
    List<Object[]> insumos = new ArrayList<>();
    List<Object[]> stock = new ArrayList<>();
    for (var i : datos.insumos()) {
      insumos.add(
          new Object[] {
            i.id(),
            ctx.tenantId(),
            i.nombre(),
            i.unidad(),
            i.costoUnitario(),
            ctx.moneda(),
            ts(i.creadoEn())
          });
      stock.add(new Object[] {ctx.tenantId(), i.id(), ctx.sucursalId(), i.cantidad(), i.minimo()});
    }
    lote(
        "insert into insumo (id, tenant_id, nombre, unidad, costo_unitario, moneda, activo,"
            + " creado_en) values (?, ?, ?, ?, ?, ?, true, ?)",
        insumos);
    lote(
        "insert into stock_insumo (tenant_id, insumo_id, sucursal_id, cantidad, minimo)"
            + " values (?, ?, ?, ?, ?)",
        stock);

    List<Object[]> recetas = new ArrayList<>();
    for (var r : datos.recetas()) {
      recetas.add(new Object[] {ctx.tenantId(), r.servicioId(), r.insumoId(), r.cantidad()});
    }
    lote(
        "insert into consumo_servicio (tenant_id, servicio_id, insumo_id, cantidad)"
            + " values (?, ?, ?, ?)",
        recetas);

    List<Object[]> movimientos = new ArrayList<>();
    for (var m : datos.movimientos()) {
      movimientos.add(
          new Object[] {
            m.id(),
            ctx.tenantId(),
            m.insumoId(),
            ctx.sucursalId(),
            m.tipo(),
            m.cantidad(),
            m.saldo(),
            m.reservaId(),
            m.nota(),
            ts(m.creadoEn())
          });
    }
    lote(
        "insert into movimiento_inventario (id, tenant_id, insumo_id, sucursal_id, tipo,"
            + " cantidad, saldo, reserva_id, nota, creado_en)"
            + " values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        movimientos);
  }

  private void insertarGastos(ContextoDemo ctx, DatosDemo datos) {
    List<Object[]> gastos = new ArrayList<>();
    for (var g : datos.gastos()) {
      Object sucursal = g.deLaSucursal() ? ctx.sucursalId() : null;
      gastos.add(
          new Object[] {
            g.id(),
            ctx.tenantId(),
            sucursal,
            Date.valueOf(g.fecha()),
            g.categoria(),
            g.descripcion(),
            g.monto(),
            ctx.moneda(),
            ts(g.creadoEn())
          });
    }
    lote(
        "insert into gasto (id, tenant_id, sucursal_id, fecha, categoria, descripcion, monto,"
            + " moneda, creado_en) values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        gastos);
  }
}
