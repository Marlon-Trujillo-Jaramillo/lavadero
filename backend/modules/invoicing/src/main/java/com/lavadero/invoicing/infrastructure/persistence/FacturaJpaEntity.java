package com.lavadero.invoicing.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Filter;

/** RLS (V28) aísla las filas por tenant_id; el {@code @FilterDef} vive en SucursalJpaEntity. */
@Entity
@Table(name = "factura")
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class FacturaJpaEntity {

  @Id private UUID id;

  @Column(name = "tenant_id", nullable = false)
  private UUID tenantId;

  @Column(name = "sucursal_id", nullable = false)
  private UUID sucursalId;

  @Column(name = "reserva_id", nullable = false)
  private UUID reservaId;

  @Column(nullable = false)
  private String prefijo;

  @Column(nullable = false)
  private long numero;

  @Column(nullable = false)
  private String estado;

  private String cufe;

  @Column(name = "pdf_url")
  private String pdfUrl;

  private String motivo;

  @Column(nullable = false)
  private BigDecimal subtotal;

  @Column(nullable = false)
  private BigDecimal iva;

  @Column(name = "porcentaje_iva", nullable = false)
  private BigDecimal porcentajeIva;

  @Column(nullable = false)
  private BigDecimal total;

  @Column(nullable = false)
  private String moneda;

  @Column(name = "adquirente_tipo_documento")
  private String adquirenteTipoDocumento;

  @Column(name = "adquirente_documento")
  private String adquirenteDocumento;

  @Column(name = "adquirente_nombre")
  private String adquirenteNombre;

  @Column(name = "adquirente_correo")
  private String adquirenteCorreo;

  @Column(name = "creada_en", nullable = false)
  private Instant creadaEn;

  @Column(name = "actualizada_en", nullable = false)
  private Instant actualizadaEn;

  protected FacturaJpaEntity() {}

  FacturaJpaEntity(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID reservaId,
      String prefijo,
      long numero,
      String estado,
      String cufe,
      String pdfUrl,
      String motivo,
      BigDecimal subtotal,
      BigDecimal iva,
      BigDecimal porcentajeIva,
      BigDecimal total,
      String moneda,
      String adquirenteTipoDocumento,
      String adquirenteDocumento,
      String adquirenteNombre,
      String adquirenteCorreo,
      Instant creadaEn,
      Instant actualizadaEn) {
    this.id = id;
    this.tenantId = tenantId;
    this.sucursalId = sucursalId;
    this.reservaId = reservaId;
    this.prefijo = prefijo;
    this.numero = numero;
    this.estado = estado;
    this.cufe = cufe;
    this.pdfUrl = pdfUrl;
    this.motivo = motivo;
    this.subtotal = subtotal;
    this.iva = iva;
    this.porcentajeIva = porcentajeIva;
    this.total = total;
    this.moneda = moneda;
    this.adquirenteTipoDocumento = adquirenteTipoDocumento;
    this.adquirenteDocumento = adquirenteDocumento;
    this.adquirenteNombre = adquirenteNombre;
    this.adquirenteCorreo = adquirenteCorreo;
    this.creadaEn = creadaEn;
    this.actualizadaEn = actualizadaEn;
  }

  UUID getId() {
    return id;
  }

  UUID getTenantId() {
    return tenantId;
  }

  UUID getSucursalId() {
    return sucursalId;
  }

  UUID getReservaId() {
    return reservaId;
  }

  String getPrefijo() {
    return prefijo;
  }

  long getNumero() {
    return numero;
  }

  String getEstado() {
    return estado;
  }

  String getCufe() {
    return cufe;
  }

  String getPdfUrl() {
    return pdfUrl;
  }

  String getMotivo() {
    return motivo;
  }

  BigDecimal getSubtotal() {
    return subtotal;
  }

  BigDecimal getIva() {
    return iva;
  }

  BigDecimal getPorcentajeIva() {
    return porcentajeIva;
  }

  BigDecimal getTotal() {
    return total;
  }

  String getMoneda() {
    return moneda;
  }

  String getAdquirenteTipoDocumento() {
    return adquirenteTipoDocumento;
  }

  String getAdquirenteDocumento() {
    return adquirenteDocumento;
  }

  String getAdquirenteNombre() {
    return adquirenteNombre;
  }

  String getAdquirenteCorreo() {
    return adquirenteCorreo;
  }

  Instant getCreadaEn() {
    return creadaEn;
  }

  Instant getActualizadaEn() {
    return actualizadaEn;
  }
}
