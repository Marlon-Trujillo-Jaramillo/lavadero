package com.lavadero.invoicing.interfaces.rest.dto;

import com.lavadero.invoicing.domain.model.Adquirente;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Datos del cliente cuando pide la factura a su nombre. Sin cuerpo = consumidor final. Los formatos
 * finos (dígitos, NIT con DV) los valida {@link Adquirente} con su mensaje.
 */
public record FacturarRequest(
    @NotNull Adquirente.TipoDocumento tipoDocumento,
    @NotBlank @Size(max = 20) String documento,
    @NotBlank @Size(max = 120) String nombre,
    @Size(max = 254) String correo) {

  public Adquirente toDomain() {
    return new Adquirente(tipoDocumento, documento, nombre, correo);
  }
}
