package com.lavadero.invoicing.domain.model;

import com.lavadero.shared.domain.AggregateRoot;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Datos con los que el lavadero factura: NIT, razón social, resolución de numeración de la DIAN
 * (prefijo + rango autorizado) y el IVA de sus servicios. Su id es el del tenant: uno por lavadero.
 *
 * <p>Lleva el consecutivo: {@link #tomarNumero()} entrega el siguiente número del rango y avanza.
 * El repositorio lo carga con bloqueo de fila para que dos facturas no tomen el mismo número.
 */
public class DatosFiscales extends AggregateRoot<UUID> {

  static final int RAZON_SOCIAL_MAX = 120;
  private static final Pattern NIT = Pattern.compile("\\d{5,15}(-\\d)?");
  private static final Pattern PREFIJO = Pattern.compile("[A-Z0-9]{1,4}");
  private static final Pattern RESOLUCION = Pattern.compile("\\d{6,30}");

  private final String nit;
  private final String razonSocial;
  private final String resolucion;
  private final String prefijo;
  private final long rangoDesde;
  private final long rangoHasta;
  private long siguienteNumero;
  private final BigDecimal porcentajeIva;
  private Instant actualizadoEn;

  public DatosFiscales(
      UUID tenantId,
      String nit,
      String razonSocial,
      String resolucion,
      String prefijo,
      long rangoDesde,
      long rangoHasta,
      long siguienteNumero,
      BigDecimal porcentajeIva,
      Instant actualizadoEn) {
    super(tenantId);
    this.nit = validar(nit, NIT, "El NIT debe tener entre 5 y 15 dígitos (y opcionalmente -DV)");
    this.razonSocial = razonSocialValida(razonSocial);
    this.resolucion =
        validar(resolucion, RESOLUCION, "El número de resolución debe tener solo dígitos");
    this.prefijo =
        validar(
            prefijo == null ? null : prefijo.strip().toUpperCase(),
            PREFIJO,
            "El prefijo debe tener de 1 a 4 letras o números");
    if (rangoDesde <= 0 || rangoDesde > rangoHasta) {
      throw new IllegalArgumentException("El rango autorizado no es válido");
    }
    if (siguienteNumero < rangoDesde) {
      throw new IllegalArgumentException("El siguiente número no puede ser menor que el rango");
    }
    this.rangoDesde = rangoDesde;
    this.rangoHasta = rangoHasta;
    this.siguienteNumero = siguienteNumero;
    Objects.requireNonNull(porcentajeIva, "porcentajeIva no puede ser nulo");
    if (porcentajeIva.signum() < 0 || porcentajeIva.compareTo(new BigDecimal("100")) > 0) {
      throw new IllegalArgumentException("El IVA debe estar entre 0 y 100");
    }
    this.porcentajeIva = porcentajeIva;
    this.actualizadoEn = Objects.requireNonNull(actualizadoEn, "actualizadoEn no puede ser nulo");
  }

  /**
   * Datos nuevos o editados. El consecutivo nunca baja de lo ya usado: {@code ultimoEmitido} es el
   * número más alto con el que ya hay factura bajo el prefijo nuevo (0 si ninguna), y si el prefijo
   * no cambia se conserva el consecutivo anterior. Así cambiar el rango, la razón social o volver a
   * un prefijo usado no choca con facturas emitidas.
   */
  public static DatosFiscales configurar(
      UUID tenantId,
      String nit,
      String razonSocial,
      String resolucion,
      String prefijo,
      long rangoDesde,
      long rangoHasta,
      BigDecimal porcentajeIva,
      DatosFiscales anteriores,
      long ultimoEmitido,
      Instant ahora) {
    long siguiente = Math.max(rangoDesde, ultimoEmitido + 1);
    if (anteriores != null
        && anteriores.prefijo.equalsIgnoreCase(prefijo == null ? "" : prefijo.strip())) {
      siguiente = Math.max(siguiente, anteriores.siguienteNumero);
    }
    return new DatosFiscales(
        tenantId,
        nit,
        razonSocial,
        resolucion,
        prefijo,
        rangoDesde,
        rangoHasta,
        siguiente,
        porcentajeIva,
        ahora);
  }

  /** Entrega el siguiente número autorizado y avanza el consecutivo. */
  public long tomarNumero(Instant ahora) {
    if (siguienteNumero > rangoHasta) {
      throw new IllegalStateException(
          "Se acabó el rango de numeración autorizado (" + prefijo + rangoHasta + ")");
    }
    long numero = siguienteNumero;
    siguienteNumero++;
    actualizadoEn = ahora;
    return numero;
  }

  public long numerosDisponibles() {
    return Math.max(0, rangoHasta - siguienteNumero + 1);
  }

  private static String validar(String valor, Pattern patron, String mensaje) {
    String limpio = valor == null ? "" : valor.strip();
    if (!patron.matcher(limpio).matches()) {
      throw new IllegalArgumentException(mensaje);
    }
    return limpio;
  }

  private static String razonSocialValida(String razonSocial) {
    String limpio = razonSocial == null ? "" : razonSocial.strip();
    if (limpio.isEmpty() || limpio.length() > RAZON_SOCIAL_MAX) {
      throw new IllegalArgumentException(
          "La razón social debe tener entre 1 y " + RAZON_SOCIAL_MAX + " caracteres");
    }
    return limpio;
  }

  public UUID getTenantId() {
    return getId();
  }

  public String getNit() {
    return nit;
  }

  public String getRazonSocial() {
    return razonSocial;
  }

  public String getResolucion() {
    return resolucion;
  }

  public String getPrefijo() {
    return prefijo;
  }

  public long getRangoDesde() {
    return rangoDesde;
  }

  public long getRangoHasta() {
    return rangoHasta;
  }

  public long getSiguienteNumero() {
    return siguienteNumero;
  }

  public BigDecimal getPorcentajeIva() {
    return porcentajeIva;
  }

  public Instant getActualizadoEn() {
    return actualizadoEn;
  }
}
