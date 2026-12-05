package com.lavadero.invoicing.application.usecase;

import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.domain.model.Adquirente;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.model.Factura;
import com.lavadero.invoicing.domain.model.TotalesFactura;
import com.lavadero.invoicing.domain.repository.DatosFiscalesRepository;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.domain.Money;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Las dos transacciones cortas de {@link FacturarReservaUseCase}. El envío al proveedor queda FUERA
 * de ambas: tarda segundos y no debe tener filas bloqueadas mientras tanto.
 *
 * <ol>
 *   <li>{@link #reservarNumero}: toma el consecutivo con la fila de datos fiscales bloqueada y
 *       guarda la factura PENDIENTE con ese número, en una sola transacción. Si algo falla después,
 *       la factura existe y se reintenta con el mismo número.
 *   <li>{@link #tomarTurnoDeEnvio}: para reenviar una que ya existe, con la fila bloqueada. Solo
 *       una petición a la vez la manda: dos clics no emiten el mismo número dos veces.
 *   <li>{@link #registrar}: guarda lo que respondió el proveedor.
 * </ol>
 */
@Component
public class TransaccionesFactura {

  private final DatosFiscalesRepository datosFiscalesRepository;
  private final FacturaRepository facturaRepository;
  private final Clock reloj;

  public TransaccionesFactura(
      DatosFiscalesRepository datosFiscalesRepository,
      FacturaRepository facturaRepository,
      Clock reloj) {
    this.datosFiscalesRepository = datosFiscalesRepository;
    this.facturaRepository = facturaRepository;
    this.reloj = reloj;
  }

  @Transactional
  public Factura reservarNumero(
      UUID reservaId, UUID sucursalId, Money precio, Adquirente adquirente) {
    DatosFiscales datos =
        datosFiscalesRepository.delTenantActualParaActualizar().orElseThrow(this::sinConfigurar);
    long numero = datos.tomarNumero(reloj.instant());
    datosFiscalesRepository.save(datos);
    Factura factura =
        Factura.pendiente(
            TenantContext.requerido(),
            sucursalId,
            reservaId,
            datos.getPrefijo(),
            numero,
            TotalesFactura.desdePrecioConIva(precio, datos.getPorcentajeIva()),
            adquirente,
            reloj.instant());
    return facturaRepository.save(factura);
  }

  /**
   * Turno que dura más que el timeout del proveedor (10 s de conexión + 30 s de lectura): si un
   * envío se cayó a la mitad, pasado este tiempo se puede reintentar.
   */
  static final Duration TURNO_DE_ENVIO = Duration.ofMinutes(2);

  /**
   * La factura marcada como "enviándose", o vacío si otro envío está en curso o ya fue aceptada.
   */
  @Transactional
  public Optional<Factura> tomarTurnoDeEnvio(UUID facturaId) {
    Factura factura =
        facturaRepository
            .findByIdParaActualizar(facturaId)
            .orElseThrow(() -> NotFoundException.de("Factura", facturaId));
    var ahora = reloj.instant();
    if (!factura.puedeEnviarse(ahora, TURNO_DE_ENVIO)) {
      return Optional.empty();
    }
    factura.tomarTurnoDeEnvio(ahora);
    return Optional.of(facturaRepository.save(factura));
  }

  @Transactional
  public Factura registrar(UUID facturaId, ResultadoEmision resultado) {
    Factura factura =
        facturaRepository
            .findById(facturaId)
            .orElseThrow(() -> NotFoundException.de("Factura", facturaId));
    var ahora = reloj.instant();
    switch (resultado.resultado()) {
      case ACEPTADA -> factura.aceptar(resultado.cufe(), resultado.pdfUrl(), ahora);
      case RECHAZADA -> factura.rechazar(resultado.motivo(), ahora);
      case EN_PROCESO -> factura.quedoEnProceso(resultado.motivo(), ahora);
      case ERROR -> factura.fallaEnvio(resultado.motivo(), ahora);
    }
    return facturaRepository.save(factura);
  }

  /** Sin bloqueo: para armar la solicitud al proveedor (NIT, razón social, resolución). */
  @Transactional(readOnly = true)
  public DatosFiscales datosFiscales() {
    return datosFiscalesRepository.delTenantActual().orElseThrow(this::sinConfigurar);
  }

  private ValidationException sinConfigurar() {
    return new ValidationException("Configura los datos de facturación antes de emitir facturas");
  }
}
