package com.lavadero.invoicing.domain.model;

import com.lavadero.shared.domain.AggregateRoot;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Factura electrónica de una reserva completada. Nace PENDIENTE con su número ya reservado y cambia
 * según lo que responda el proveedor. El número no cambia nunca: si hay que reenviarla, va con el
 * mismo (un número nuevo para la misma venta podría terminar en dos facturas).
 */
public class Factura extends AggregateRoot<UUID> {

  static final int MOTIVO_MAX = 500;

  private final UUID tenantId;
  private final UUID sucursalId;
  private final UUID reservaId;
  private final String prefijo;
  private final long numero;
  private final TotalesFactura totales;
  private final Adquirente adquirente;
  private final Instant creadaEn;
  private EstadoFactura estado;
  private String cufe;
  private String pdfUrl;
  private String motivo;
  private Instant actualizadaEn;

  public Factura(
      UUID id,
      UUID tenantId,
      UUID sucursalId,
      UUID reservaId,
      String prefijo,
      long numero,
      TotalesFactura totales,
      Adquirente adquirente,
      EstadoFactura estado,
      String cufe,
      String pdfUrl,
      String motivo,
      Instant creadaEn,
      Instant actualizadaEn) {
    super(id);
    this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
    this.sucursalId = Objects.requireNonNull(sucursalId, "sucursalId");
    this.reservaId = Objects.requireNonNull(reservaId, "reservaId");
    this.prefijo = Objects.requireNonNull(prefijo, "prefijo");
    if (numero <= 0) {
      throw new IllegalArgumentException("El número de la factura debe ser positivo");
    }
    this.numero = numero;
    this.totales = Objects.requireNonNull(totales, "totales");
    this.adquirente = adquirente;
    this.estado = Objects.requireNonNull(estado, "estado");
    this.cufe = cufe;
    this.pdfUrl = pdfUrl;
    this.motivo = motivo;
    this.creadaEn = Objects.requireNonNull(creadaEn, "creadaEn");
    this.actualizadaEn = Objects.requireNonNull(actualizadaEn, "actualizadaEn");
  }

  public static Factura pendiente(
      UUID tenantId,
      UUID sucursalId,
      UUID reservaId,
      String prefijo,
      long numero,
      TotalesFactura totales,
      Adquirente adquirente,
      Instant ahora) {
    return new Factura(
        UUID.randomUUID(),
        tenantId,
        sucursalId,
        reservaId,
        prefijo,
        numero,
        totales,
        adquirente,
        EstadoFactura.PENDIENTE,
        null,
        null,
        null,
        ahora,
        ahora);
  }

  public void aceptar(String cufe, String pdfUrl, Instant ahora) {
    if (cufe == null || cufe.isBlank()) {
      throw new IllegalArgumentException("Una factura aceptada necesita su CUFE");
    }
    cambiar(EstadoFactura.ACEPTADA, ahora);
    this.cufe = cufe;
    this.pdfUrl = pdfUrl;
    this.motivo = null;
  }

  public void rechazar(String motivo, Instant ahora) {
    cambiar(EstadoFactura.RECHAZADA, ahora);
    this.motivo = recortar(motivo);
  }

  public void quedoEnProceso(String motivo, Instant ahora) {
    cambiar(EstadoFactura.EN_PROCESO, ahora);
    this.motivo = recortar(motivo);
  }

  public void fallaEnvio(String motivo, Instant ahora) {
    cambiar(EstadoFactura.ERROR_ENVIO, ahora);
    this.motivo = recortar(motivo);
  }

  /**
   * Si se puede mandar (o volver a mandar) al proveedor ahora. Nunca si ya fue aceptada. Si está
   * PENDIENTE o EN_PROCESO y cambió hace menos de {@code turno}, otro envío está en curso o la DIAN
   * aún la procesa: mandarla otra vez emitiría el mismo número dos veces.
   */
  public boolean puedeEnviarse(Instant ahora, Duration turno) {
    if (estado == EstadoFactura.ACEPTADA) {
      return false;
    }
    boolean enVuelo = estado == EstadoFactura.PENDIENTE || estado == EstadoFactura.EN_PROCESO;
    return !enVuelo || !actualizadaEn.plus(turno).isAfter(ahora);
  }

  /** Marca que esta petición la está enviando; las demás esperan a que termine el turno. */
  public void tomarTurnoDeEnvio(Instant ahora) {
    quedoEnProceso("Enviando al proveedor", ahora);
  }

  /** Una factura aceptada ya es definitiva ante la DIAN: no vuelve a ningún otro estado. */
  private void cambiar(EstadoFactura nuevo, Instant ahora) {
    if (estado == EstadoFactura.ACEPTADA) {
      throw new IllegalStateException("La factura " + numeroCompleto() + " ya fue aceptada");
    }
    this.estado = nuevo;
    this.actualizadaEn = Objects.requireNonNull(ahora, "ahora");
  }

  private static String recortar(String motivo) {
    if (motivo == null || motivo.isBlank()) {
      return null;
    }
    String limpio = motivo.strip();
    return limpio.length() <= MOTIVO_MAX ? limpio : limpio.substring(0, MOTIVO_MAX);
  }

  public String numeroCompleto() {
    return prefijo + numero;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public UUID getSucursalId() {
    return sucursalId;
  }

  public UUID getReservaId() {
    return reservaId;
  }

  public String getPrefijo() {
    return prefijo;
  }

  public long getNumero() {
    return numero;
  }

  public TotalesFactura getTotales() {
    return totales;
  }

  /** Vacío = consumidor final. */
  public Optional<Adquirente> getAdquirente() {
    return Optional.ofNullable(adquirente);
  }

  public EstadoFactura getEstado() {
    return estado;
  }

  public Optional<String> getCufe() {
    return Optional.ofNullable(cufe);
  }

  public Optional<String> getPdfUrl() {
    return Optional.ofNullable(pdfUrl);
  }

  public Optional<String> getMotivo() {
    return Optional.ofNullable(motivo);
  }

  public Instant getCreadaEn() {
    return creadaEn;
  }

  public Instant getActualizadaEn() {
    return actualizadaEn;
  }
}
