package com.lavadero.invoicing.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Filter;

/**
 * Uno por lavadero: la clave primaria ES el tenant_id. RLS (V28) aísla las filas; el
 * {@code @FilterDef} vive en {@code SucursalJpaEntity}, aquí solo se referencia.
 */
@Entity
@Table(name = "datos_fiscales")
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class DatosFiscalesJpaEntity {

  @Id
  @Column(name = "tenant_id")
  private UUID tenantId;

  @Column(nullable = false)
  private String nit;

  @Column(name = "razon_social", nullable = false)
  private String razonSocial;

  @Column(nullable = false)
  private String resolucion;

  @Column(nullable = false)
  private String prefijo;

  @Column(name = "rango_desde", nullable = false)
  private long rangoDesde;

  @Column(name = "rango_hasta", nullable = false)
  private long rangoHasta;

  @Column(name = "siguiente_numero", nullable = false)
  private long siguienteNumero;

  @Column(name = "porcentaje_iva", nullable = false)
  private BigDecimal porcentajeIva;

  @Column(name = "actualizado_en", nullable = false)
  private Instant actualizadoEn;

  protected DatosFiscalesJpaEntity() {}

  DatosFiscalesJpaEntity(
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
    this.tenantId = tenantId;
    this.nit = nit;
    this.razonSocial = razonSocial;
    this.resolucion = resolucion;
    this.prefijo = prefijo;
    this.rangoDesde = rangoDesde;
    this.rangoHasta = rangoHasta;
    this.siguienteNumero = siguienteNumero;
    this.porcentajeIva = porcentajeIva;
    this.actualizadoEn = actualizadoEn;
  }

  UUID getTenantId() {
    return tenantId;
  }

  String getNit() {
    return nit;
  }

  String getRazonSocial() {
    return razonSocial;
  }

  String getResolucion() {
    return resolucion;
  }

  String getPrefijo() {
    return prefijo;
  }

  long getRangoDesde() {
    return rangoDesde;
  }

  long getRangoHasta() {
    return rangoHasta;
  }

  long getSiguienteNumero() {
    return siguienteNumero;
  }

  BigDecimal getPorcentajeIva() {
    return porcentajeIva;
  }

  Instant getActualizadoEn() {
    return actualizadoEn;
  }
}
