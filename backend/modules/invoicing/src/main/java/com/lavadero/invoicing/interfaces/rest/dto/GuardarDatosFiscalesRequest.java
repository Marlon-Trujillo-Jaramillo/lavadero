package com.lavadero.invoicing.interfaces.rest.dto;

import com.lavadero.invoicing.application.command.GuardarDatosFiscalesCommand;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Los formatos finos (dígitos del NIT, prefijo) los valida el dominio con su mensaje. */
public record GuardarDatosFiscalesRequest(
    @NotBlank @Size(max = 20) String nit,
    @NotBlank @Size(max = 120) String razonSocial,
    @NotBlank @Size(max = 30) String resolucion,
    @NotBlank @Size(max = 4) String prefijo,
    @Positive long rangoDesde,
    @Positive long rangoHasta,
    @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal porcentajeIva) {

  public GuardarDatosFiscalesCommand toCommand() {
    return new GuardarDatosFiscalesCommand(
        nit, razonSocial, resolucion, prefijo, rangoDesde, rangoHasta, porcentajeIva);
  }
}
