package com.lavadero.scheduling.domain.model;

import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Porcentaje de comisión de un empleado (0–100, dos decimales). Se congela en la reserva al
 * completarla, como el precio: cambiarlo después no altera comisiones pasadas (spec 022).
 */
public record PorcentajeComision(BigDecimal valor) {

  private static final BigDecimal CIEN = new BigDecimal("100");

  public static final PorcentajeComision CERO = new PorcentajeComision(BigDecimal.ZERO);

  public PorcentajeComision {
    Objects.requireNonNull(valor, "valor no puede ser nulo");
    if (valor.signum() < 0 || valor.compareTo(CIEN) > 0) {
      throw new IllegalArgumentException("El porcentaje de comisión debe estar entre 0 y 100");
    }
    valor = valor.setScale(2, RoundingMode.HALF_UP);
  }

  public static PorcentajeComision de(BigDecimal valor) {
    return new PorcentajeComision(valor);
  }

  /** Comisión sobre un precio cobrado, redondeada al peso (HALF_UP). */
  public Money aplicarA(Money precio) {
    BigDecimal monto = precio.monto().multiply(valor).divide(CIEN, 0, RoundingMode.HALF_UP);
    return Money.de(monto, precio.moneda());
  }
}
