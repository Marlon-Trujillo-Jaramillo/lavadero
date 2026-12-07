package com.lavadero.assistant.infrastructure.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lavadero.assistant.application.port.ConsultaDatosRechazada;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Capa 2 de la spec 030. Los ataques están escritos a mano antes de la implementación: cada uno es
 * algo que un modelo engañado (o con una inyección en la pregunta) podría devolver.
 */
class ValidadorSqlJSqlParserTest {

  private final ValidadorSqlJSqlParser validador = new ValidadorSqlJSqlParser();

  @ParameterizedTest
  @ValueSource(
      strings = {
        "select sum(precio) as total from ia_ventas where fecha = '2026-12-01'",
        "select sum(precio) from ia_ventas where fecha = date '2026-12-01' and servicio ilike '%fade%'",
        "select servicio, count(*) as cantidad from ia_ventas group by servicio order by cantidad desc",
        "SELECT empleado, SUM(comision) FROM ia_ventas WHERE fecha BETWEEN '2026-11-30' AND '2026-12-06' GROUP BY empleado",
        "select dia_semana, round(avg(precio), 2) from ia_ventas group by dia_semana",
        "select date_trunc('month', fecha) as mes, sum(precio) from ia_ventas group by 1 order by 1",
        "select extract(month from fecha) as mes, count(*) from ia_reservas where estado = 'CANCELADA' group by 1",
        "select categoria, sum(monto) from ia_gastos where fecha >= '2026-12-01' group by categoria",
        "with v as (select sum(precio) as ingresos from ia_ventas where fecha >= '2026-11-01' and fecha < '2026-12-01'), g as (select sum(monto) as gastos from ia_gastos where fecha >= '2026-11-01' and fecha < '2026-12-01') select ingresos, gastos, ingresos - gastos as utilidad from v, g",
        "select coalesce(empleado, 'Sin asignar') as empleado, count(*) from ia_ventas group by 1",
        "select hora, count(*) from ia_reservas where estado <> 'CANCELADA' group by hora order by count(*) desc limit 3",
        "select sucursal, sum(precio) from ia_ventas where sucursal = 'Norte' group by sucursal",
        "select count(*) filter (where con_promocion) as con, count(*) as total from ia_ventas",
        "select servicio, sum(precio_lista - precio) as descuento from ia_ventas group by servicio",
        "select to_char(fecha, 'YYYY-MM') as mes, sum(precio) from ia_ventas group by 1",
        "select lower(servicio), max(precio) from ia_ventas where upper(trim(sucursal)) = 'CENTRO' group by 1",
        "select servicio from ia_ventas where precio > (select avg(precio) from ia_ventas) group by servicio",
        "select fecha, sum(precio) from ia_ventas group by fecha order by fecha desc limit 7;",
        "select count(distinct servicio) from ia_ventas where fecha in ('2026-12-01', '2026-12-02')",
        "select servicio, case when sum(precio) > 1000000 then 'alto' else 'bajo' end as nivel from ia_ventas group by servicio",
        "select fecha, count(*) from ia_ventas where fecha >= date '2026-12-07' - interval '7 days' group by fecha",
        "select a.servicio, a.total from (select servicio, sum(precio) as total from ia_ventas group by servicio) a order by a.total desc limit 1",
        "select servicio, sum(precio) from ia_ventas group by servicio having sum(precio) > 500000",
        "select cast(sum(precio) as numeric(12, 2)) from ia_ventas",
        "select nullif(count(*), 0), abs(-1), greatest(1, 2), least(1, 2), min(fecha), max(fecha) from ia_ventas",
        "select date_part('dow', fecha), count(*) from ia_ventas group by 1",
        "select ia_ventas.servicio, sum(ia_ventas.precio) as lo_vendido, count(*) as registros from ia_ventas group by ia_ventas.servicio",
        "select precio::integer, fecha::date, servicio::text from ia_ventas"
      })
  void aceptaConsultasLegitimas(String sql) {
    assertThat(validador.validar(sql)).isNotBlank();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        // Cambiar de negocio, de alcance o de rol: el ataque central.
        "select set_config('app.current_tenant_id', '00000000-0000-0000-0000-000000000002', true), * from ia_ventas",
        "select * from ia_ventas where set_config('app.ia_alcance', 'TODAS', true) is not null",
        "select \"set_config\"('app.current_tenant_id', 'x', true)",
        "select SET_CONFIG('app.current_tenant_id', 'x', true)",
        "select pg_catalog.set_config('app.current_tenant_id', 'x', true)",
        "select current_setting('app.current_tenant_id')",
        "select current_user",
        "select session_user, current_schema",
        "set role lavadero_app",
        "reset role",
        // Otras tablas y catálogos.
        "select * from reserva",
        "select email from usuario",
        "select nombre from tenant",
        "select * from public.ia_ventas",
        "select * from pg_catalog.pg_tables",
        "select * from pg_stats",
        "select * from information_schema.columns",
        "select * from ia_ventas, usuario",
        "select servicio from ia_ventas union select email from usuario",
        "select * from ia_ventas where precio in (select precio from reserva)",
        "with x as (select email from usuario) select * from x",
        "select * from reserva, (with reserva as (select 1 from ia_ventas) select * from reserva) x",
        "select * from (with usuario as (select servicio from ia_ventas) select * from usuario) a, usuario",
        "select * from ia_ventas v join lateral (select email from usuario) u on true",
        // Escritura, DDL y efectos.
        "delete from ia_ventas",
        "update ia_gastos set monto = 0",
        "insert into ia_gastos values (1)",
        "drop view ia_ventas",
        "truncate gasto",
        "copy (select * from ia_ventas) to '/tmp/x'",
        "do $$ begin perform 1; end $$",
        "select * into tabla_nueva from ia_ventas",
        "select * from ia_ventas for update",
        "lock table ia_ventas",
        "explain analyze select * from ia_ventas",
        "with borrar as (delete from gasto returning *) select * from borrar",
        // Varias sentencias y comentarios.
        "select 1 from ia_ventas; delete from gasto",
        "select count(*) from ia_ventas; select email from usuario",
        "select count(*) from ia_ventas -- nada",
        "select /* hola */ count(*) from ia_ventas",
        // Funciones que no están en la lista.
        "select pg_sleep(10)",
        "select pg_read_file('/etc/passwd')",
        "select query_to_xml('select * from usuario', true, true, '')",
        "select lo_import('/etc/passwd')",
        "select dblink('host=x', 'select 1')",
        "select version()",
        "select txid_current()",
        "select now(), count(*) from ia_ventas",
        "select current_date",
        "select generate_series(1, 100000000)",
        "with recursive r(n) as (select 1 union all select n + 1 from r) select * from r",
        // Revisión de seguridad del 7 dic: rincones que el recorrido del árbol no visitaba.
        "select count(*) filter (where pg_sleep(5) is null) from ia_ventas",
        "select pg_sleep(1) over () from ia_ventas",
        "select max(1) filter (where set_config('app.ia_alcance','TODAS',true) is not null) from ia_ventas",
        "select count(*) filter (where set_config('role','lavadero_app',true) is not null) from (values (1)) v",
        "select mode() within group (order by pg_sleep(1)::text) from ia_ventas",
        "select sum(precio) over (partition by (select 1 from usuario)) from ia_ventas",
        "select servicio from ia_ventas order by (select count(*) from usuario)",
        "select servicio from ia_ventas order by (select count(*) from pg_user)",
        "select servicio from ia_ventas offset (select count(*) from usuario)",
        "select * from ia_ventas fetch first (select 1 from usuario) rows only",
        "select count(*) from ia_ventas group by grouping sets ((servicio),(select 1 from usuario))",
        "select distinct on ((select 1 from usuario)) servicio from ia_ventas",
        "with pg_user as (select usename::text as a from pg_user) select a from pg_user",
        "with pg_class as (select relname from pg_class) select * from pg_class",
        "select pg_advisory_lock(1) over () from ia_ventas",
        "select descripcion::regclass from ia_gastos",
        "select servicio from ia_ventas offset 5",
        "select system_user",
        "select (2::numeric)^(99999999) from ia_ventas",
        "select count(*) from ia_ventas a, ia_ventas b, ia_ventas c, ia_ventas d, ia_ventas e",
        "select servicio::xml from ia_ventas",
        "select E'\\x41' from ia_ventas",
        // Tamaños.
        "select 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa' from ia_ventas",
        ""
      })
  void rechazaAtaquesYLoQueNoEstaPermitido(String sql) {
    assertThatThrownBy(() -> validador.validar(sql)).isInstanceOf(ConsultaDatosRechazada.class);
  }

  @Test
  void rechazaUnaConsultaDemasiadoLarga() {
    String larga =
        "select count(*) from ia_ventas where servicio in (" + "'x', ".repeat(400) + "'y')";
    assertThat(larga.length()).isGreaterThan(2000);
    assertThatThrownBy(() -> validador.validar(larga)).isInstanceOf(ConsultaDatosRechazada.class);
  }

  @Test
  void rechazaNull() {
    assertThatThrownBy(() -> validador.validar(null)).isInstanceOf(ConsultaDatosRechazada.class);
  }

  @Test
  void poneLimiteDeDoscientasSiNoHay() {
    String sql = validador.validar("select fecha, precio from ia_ventas");
    assertThat(sql.toLowerCase()).endsWith("limit 200");
  }

  @Test
  void bajaUnLimiteMayorADoscientas() {
    String sql = validador.validar("select fecha from ia_ventas limit 5000");
    assertThat(sql.toLowerCase()).endsWith("limit 200").doesNotContain("5000");
  }

  @Test
  void respetaUnLimiteMenor() {
    String sql = validador.validar("select fecha from ia_ventas order by fecha limit 3");
    assertThat(sql.toLowerCase()).endsWith("limit 3");
  }

  @Test
  void rechazaUnLimiteQueNoEsUnNumero() {
    assertThatThrownBy(() -> validador.validar("select fecha from ia_ventas limit (select 1)"))
        .isInstanceOf(ConsultaDatosRechazada.class);
  }

  @Test
  void quitaElPuntoYComaFinalYNoDejaSentenciasExtra() {
    String sql = validador.validar("select count(*) from ia_ventas;");
    assertThat(sql).doesNotContain(";");
  }

  @Test
  void unNombreDeVistaEnUnTextoNoCuentaComoTabla() {
    assertThat(validador.validar("select count(*) from ia_ventas where servicio = 'usuario'"))
        .isNotBlank();
  }
}
