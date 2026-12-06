package com.lavadero.bootstrap.demo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Todo lo que el demo siembra para su tenant: datos puros, sin acceso a base de datos. */
public record DatosDemo(
    LocalDate hoy,
    Instant generadoEn,
    List<ServicioDemo> servicios,
    List<ClienteDemo> clientes,
    List<VehiculoDemo> vehiculos,
    List<PromocionDemo> promociones,
    List<ReservaDemo> reservas,
    List<ChecklistDemo> checklist,
    List<IncidenciaDemo> incidencias,
    List<InsumoDemo> insumos,
    List<RecetaDemo> recetas,
    List<MovimientoDemo> movimientos,
    List<GastoDemo> gastos) {

  /** Tenant, sucursal y personal ya existentes sobre los que se genera. */
  public record ContextoDemo(
      UUID tenantId,
      UUID sucursalId,
      int capacidad,
      UUID empleadoId,
      String moneda,
      List<EmpleadoContexto> empleados) {

    public ContextoDemo(
        UUID tenantId, UUID sucursalId, int capacidad, UUID empleadoId, String moneda) {
      this(tenantId, sucursalId, capacidad, empleadoId, moneda, List.of());
    }
  }

  /** Empleado del demo con su porcentaje de comisión (spec 022). */
  public record EmpleadoContexto(UUID id, BigDecimal comisionPorcentaje) {}

  public record ServicioDemo(
      UUID id, String nombre, String descripcion, int minutos, BigDecimal precio, boolean activo) {}

  /** El perfil es la intención con la que se generó el cliente, para poder probar el CRM. */
  public record ClienteDemo(UUID id, String nombre, String email, PerfilCliente perfil) {}

  public enum PerfilCliente {
    FRECUENTE,
    OCASIONAL,
    NUEVO,
    EN_RIESGO,
    SIN_VISITAS
  }

  public record VehiculoDemo(
      UUID id,
      UUID clienteId,
      String placa,
      String tipo,
      String marca,
      String color,
      Instant creadoEn) {}

  public record PromocionDemo(
      UUID id,
      String nombre,
      String codigo,
      int porcentaje,
      LocalDate vigenteDesde,
      LocalDate vigenteHasta,
      int usosMaximos,
      int usos,
      Instant creadaEn) {}

  public record ReservaDemo(
      UUID id,
      UUID servicioId,
      UUID clienteId,
      UUID vehiculoId,
      String placa,
      Instant inicio,
      Instant fin,
      int minutos,
      BigDecimal precio,
      BigDecimal precioLista,
      UUID promocionId,
      String estado) {}

  public record ChecklistDemo(
      UUID id, UUID reservaId, String tipo, boolean completado, Instant completadoEn) {}

  public record IncidenciaDemo(
      UUID id, UUID reservaId, String categoria, String descripcion, Instant creadoEn) {}

  /** {@code cantidad} es el stock actual de la sucursal; {@code minimo} su umbral de reposición. */
  public record InsumoDemo(
      UUID id,
      String nombre,
      String unidad,
      BigDecimal costoUnitario,
      BigDecimal minimo,
      BigDecimal cantidad,
      Instant creadoEn) {}

  public record RecetaDemo(UUID servicioId, UUID insumoId, BigDecimal cantidad) {}

  public record MovimientoDemo(
      UUID id,
      UUID insumoId,
      String tipo,
      BigDecimal cantidad,
      BigDecimal saldo,
      UUID reservaId,
      String nota,
      Instant creadoEn) {}

  public record GastoDemo(
      UUID id,
      LocalDate fecha,
      String categoria,
      String descripcion,
      BigDecimal monto,
      boolean deLaSucursal,
      Instant creadoEn) {}
}
