package com.lavadero.scheduling.domain.model;

import com.lavadero.shared.domain.AggregateRoot;
import com.lavadero.shared.domain.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Una reserva de un {@code Servicio} (catalog) en una {@code Sucursal} (tenant-management) para un
 * cliente, en un horario concreto. {@code duracionEstimadaMinutos} y {@code precio} se CONGELAN al
 * crear la reserva (copiados del Servicio en ese momento): si el catálogo cambia después, no debe
 * afectar reservas ya hechas.
 *
 * <p>Máquina de estados: PENDIENTE -&gt; EN_PROGRESO -&gt; COMPLETADA, con CANCELADA alcanzable
 * desde PENDIENTE o EN_PROGRESO. Las transiciones inválidas son un error de programación/uso
 * indebido del dominio (no un error de validación de input), por eso lanzan {@link
 * IllegalStateException} y no una excepción de aplicación.
 */
public class Reserva extends AggregateRoot<UUID> {

  private final UUID tenantId;
  private final UUID sucursalId;
  private final UUID servicioId;
  private final UUID clienteId;
  private final Instant fechaHoraInicio;
  private final int duracionEstimadaMinutos;
  private final Money precio;
  private ReservaEstado estado;
  private final VehiculoReservado vehiculo;
  private final PromocionAplicada promocion;
  private UUID empleadoId;
  private PorcentajeComision comision;

  public Reserva(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      ReservaEstado estado) {
    this(
        id,
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        estado,
        null);
  }

  /** {@code vehiculo} es opcional: el cliente puede reservar sin elegir uno. */
  public Reserva(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      ReservaEstado estado,
      VehiculoReservado vehiculo) {
    this(
        id,
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        estado,
        vehiculo,
        null);
  }

  /**
   * {@code promocion} es opcional. Si viene, {@code precio} es el precio final (ya con el
   * descuento) y nunca supera el precio de lista.
   */
  public Reserva(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      ReservaEstado estado,
      VehiculoReservado vehiculo,
      PromocionAplicada promocion) {
    super(id);
    this.tenantId = Objects.requireNonNull(tenantId, "tenantId no puede ser nulo");
    this.sucursalId = Objects.requireNonNull(sucursalId, "sucursalId no puede ser nulo");
    this.servicioId = Objects.requireNonNull(servicioId, "servicioId no puede ser nulo");
    this.clienteId = Objects.requireNonNull(clienteId, "clienteId no puede ser nulo");
    this.fechaHoraInicio =
        Objects.requireNonNull(fechaHoraInicio, "fechaHoraInicio no puede ser nula");
    if (duracionEstimadaMinutos < 1) {
      throw new IllegalArgumentException("duracionEstimadaMinutos debe ser al menos 1");
    }
    this.duracionEstimadaMinutos = duracionEstimadaMinutos;
    this.precio = Objects.requireNonNull(precio, "precio no puede ser nulo");
    this.estado = Objects.requireNonNull(estado, "estado no puede ser nulo");
    this.vehiculo = vehiculo;
    if (promocion != null && precio.monto().compareTo(promocion.precioLista().monto()) > 0) {
      throw new IllegalArgumentException("El precio con promoción no puede superar el de lista");
    }
    this.promocion = promocion;
  }

  /**
   * Rehidratación completa (persistencia). {@code empleadoId} y {@code comision} son opcionales; la
   * comisión solo existe en una reserva COMPLETADA con empleado.
   */
  public Reserva(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      ReservaEstado estado,
      VehiculoReservado vehiculo,
      PromocionAplicada promocion,
      UUID empleadoId,
      PorcentajeComision comision) {
    this(
        id,
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        estado,
        vehiculo,
        promocion);
    this.empleadoId = empleadoId;
    this.comision = comision;
  }

  public static Reserva nueva(
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio) {
    return new Reserva(
        UUID.randomUUID(),
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        ReservaEstado.PENDIENTE);
  }

  public static Reserva nueva(
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      VehiculoReservado vehiculo) {
    return new Reserva(
        UUID.randomUUID(),
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        ReservaEstado.PENDIENTE,
        vehiculo);
  }

  public static Reserva nueva(
      UUID tenantId,
      UUID sucursalId,
      UUID servicioId,
      UUID clienteId,
      Instant fechaHoraInicio,
      int duracionEstimadaMinutos,
      Money precio,
      VehiculoReservado vehiculo,
      PromocionAplicada promocion) {
    return new Reserva(
        UUID.randomUUID(),
        tenantId,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        duracionEstimadaMinutos,
        precio,
        ReservaEstado.PENDIENTE,
        vehiculo,
        promocion);
  }

  public Optional<PromocionAplicada> getPromocion() {
    return Optional.ofNullable(promocion);
  }

  public Optional<VehiculoReservado> getVehiculo() {
    return Optional.ofNullable(vehiculo);
  }

  /**
   * Asigna (o quita, con {@code null}) el empleado que atiende. Solo mientras la reserva está
   * activa: una completada ya tiene su comisión congelada.
   */
  public void asignarEmpleado(UUID empleadoId) {
    if (!estaActiva()) {
      throw new IllegalStateException(
          "Solo se asigna empleado a una reserva activa (estado actual: %s)".formatted(estado));
    }
    this.empleadoId = empleadoId;
  }

  /**
   * Inicia y, si nadie la tiene asignada, se la queda {@code empleadoQueInicia} (si no es nulo).
   */
  public void iniciar(UUID empleadoQueInicia) {
    iniciar();
    if (empleadoId == null) {
      empleadoId = empleadoQueInicia;
    }
  }

  public void iniciar() {
    if (estado != ReservaEstado.PENDIENTE) {
      throw new IllegalStateException(
          "Solo una reserva PENDIENTE puede iniciarse (estado actual: %s)".formatted(estado));
    }
    estado = ReservaEstado.EN_PROGRESO;
  }

  public void completar() {
    completar(null);
  }

  /**
   * Completa y congela el porcentaje vigente del empleado asignado ({@code null} = desconocido, se
   * congela 0). Sin empleado no hay comisión.
   */
  public void completar(PorcentajeComision porcentajeDelEmpleado) {
    if (estado != ReservaEstado.EN_PROGRESO) {
      throw new IllegalStateException(
          "Solo una reserva EN_PROGRESO puede completarse (estado actual: %s)".formatted(estado));
    }
    estado = ReservaEstado.COMPLETADA;
    if (empleadoId != null) {
      comision = porcentajeDelEmpleado == null ? PorcentajeComision.CERO : porcentajeDelEmpleado;
    }
  }

  public Optional<UUID> getEmpleadoId() {
    return Optional.ofNullable(empleadoId);
  }

  public Optional<PorcentajeComision> getComision() {
    return Optional.ofNullable(comision);
  }

  public Optional<Money> getComisionMonto() {
    return getComision().map(c -> c.aplicarA(precio));
  }

  /** ¿Esta reserva ocupa a {@code empleado} en algún momento de [inicio, fin)? */
  public boolean ocupaA(UUID empleado, Instant inicio, Instant fin) {
    return empleado.equals(empleadoId)
        && estaActiva()
        && fechaHoraInicio.isBefore(fin)
        && inicio.isBefore(getFechaHoraFin());
  }

  /**
   * Solo una reserva que no ha iniciado puede cancelarse (ver docs/specs/002-agenda-reservas.md).
   */
  public void cancelar() {
    if (estado != ReservaEstado.PENDIENTE) {
      throw new IllegalStateException(
          "Solo una reserva PENDIENTE puede cancelarse (estado actual: %s)".formatted(estado));
    }
    estado = ReservaEstado.CANCELADA;
  }

  public Instant getFechaHoraFin() {
    return fechaHoraInicio.plus(Duration.ofMinutes(duracionEstimadaMinutos));
  }

  /** Activas = ocupan cupo de la sucursal (no terminadas ni canceladas). */
  public boolean estaActiva() {
    return estado == ReservaEstado.PENDIENTE || estado == ReservaEstado.EN_PROGRESO;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public UUID getSucursalId() {
    return sucursalId;
  }

  public UUID getServicioId() {
    return servicioId;
  }

  public UUID getClienteId() {
    return clienteId;
  }

  public Instant getFechaHoraInicio() {
    return fechaHoraInicio;
  }

  public int getDuracionEstimadaMinutos() {
    return duracionEstimadaMinutos;
  }

  public Money getPrecio() {
    return precio;
  }

  public ReservaEstado getEstado() {
    return estado;
  }
}
