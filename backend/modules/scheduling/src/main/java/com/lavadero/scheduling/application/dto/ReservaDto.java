package com.lavadero.scheduling.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReservaDto(
    UUID id,
    UUID sucursalId,
    UUID servicioId,
    UUID clienteId,
    Instant fechaHoraInicio,
    Instant fechaHoraFin,
    int duracionEstimadaMinutos,
    BigDecimal precio,
    String moneda,
    String estado,
    UUID vehiculoId,
    String vehiculoPlaca,
    UUID promocionId,
    BigDecimal precioLista,
    String clienteNombre,
    String clienteTelefono,
    UUID empleadoId,
    String empleadoNombre) {

  /**
   * Copia con el contacto del cliente para los avisos por WhatsApp (solo la agenda del staff lo
   * llena; en el resto de endpoints ambos campos son {@code null}).
   */
  public ReservaDto conContacto(String nombre, String telefono) {
    return new ReservaDto(
        id,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        fechaHoraFin,
        duracionEstimadaMinutos,
        precio,
        moneda,
        estado,
        vehiculoId,
        vehiculoPlaca,
        promocionId,
        precioLista,
        nombre,
        telefono,
        empleadoId,
        empleadoNombre);
  }

  /** Copia con el nombre del empleado asignado (spec 022). */
  public ReservaDto conEmpleadoNombre(String nombre) {
    return new ReservaDto(
        id,
        sucursalId,
        servicioId,
        clienteId,
        fechaHoraInicio,
        fechaHoraFin,
        duracionEstimadaMinutos,
        precio,
        moneda,
        estado,
        vehiculoId,
        vehiculoPlaca,
        promocionId,
        precioLista,
        clienteNombre,
        clienteTelefono,
        empleadoId,
        nombre);
  }
}
