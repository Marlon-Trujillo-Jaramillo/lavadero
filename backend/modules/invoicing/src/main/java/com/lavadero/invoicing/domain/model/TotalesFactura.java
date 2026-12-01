package com.lavadero.invoicing.domain.model;

import com.lavadero.shared.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Subtotal + IVA = total. Los precios del lavadero se publican con IVA incluido (así los ve el
 * cliente), así que el IVA se saca del total: subtotal = total / (1 + %/100), redondeado a dos
 * decimales, e IVA = total − subtotal (la suma cuadra siempre, sin centavos perdidos).
 */
public record TotalesFactura(Money subtotal, Money iva, Money total, BigDecimal porcentajeIva) {

  private static final BigDecimal CIEN = new BigDecimal("100");

  public TotalesFactura {
    Objects.requireNonNull(subtotal, "subtotal");
    Objects.requireNonNull(iva, "iva");
    Objects.requireNonNull(total, "total");
    Objects.requireNonNull(porcentajeIva, "porcentajeIva");
  }

  public static TotalesFactura desdePrecioConIva(Money total, BigDecimal porcentajeIva) {
    if (!total.esMayorQue(Money.cero(total.moneda()))) {
      throw new IllegalArgumentException("El total de la factura debe ser mayor que cero");
    }
    BigDecimal divisor = BigDecimal.ONE.add(porcentajeIva.divide(CIEN));
    BigDecimal subtotal = total.monto().divide(divisor, 2, RoundingMode.HALF_UP);
    BigDecimal iva = total.monto().subtract(subtotal);
    return new TotalesFactura(
        Money.de(subtotal, total.moneda()), Money.de(iva, total.moneda()), total, porcentajeIva);
  }
}
