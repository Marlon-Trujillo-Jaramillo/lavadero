package com.lavadero.invoicing.application.usecase;

import com.lavadero.catalog.application.usecase.ObtenerServicioPorIdUseCase;
import com.lavadero.invoicing.application.command.FacturarReservaCommand;
import com.lavadero.invoicing.application.dto.FacturaDto;
import com.lavadero.invoicing.application.port.EmisorFacturas;
import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.application.port.SolicitudEmision;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.model.EstadoFactura;
import com.lavadero.invoicing.domain.model.Factura;
import com.lavadero.invoicing.domain.repository.FacturaRepository;
import com.lavadero.scheduling.application.command.ReservaStaffCommand;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.ObtenerReservaUseCase;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.shared.domain.Money;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Factura un servicio completado. Primera vez: reserva el número y crea la factura PENDIENTE
 * (transacción corta), la envía al proveedor y guarda el resultado. Si ya existe y no fue aceptada,
 * la reenvía con el MISMO número, pero solo si nadie más la está enviando (ver {@link
 * TransaccionesFactura#tomarTurnoDeEnvio}); si ya fue aceptada, la devuelve tal cual (repetir no
 * factura dos veces).
 *
 * <p>Sin {@code @Transactional}: el envío tarda segundos y no debe ocurrir con filas bloqueadas.
 * Las transacciones viven en {@link TransaccionesFactura}.
 */
@Service
public class FacturarReservaUseCase implements UseCase<FacturarReservaCommand, FacturaDto> {

  static final String COMPLETADA = "COMPLETADA";

  private final ObtenerReservaUseCase obtenerReserva;
  private final ObtenerServicioPorIdUseCase obtenerServicio;
  private final FacturaRepository facturaRepository;
  private final TransaccionesFactura transacciones;
  private final EmisorFacturas emisor;

  public FacturarReservaUseCase(
      ObtenerReservaUseCase obtenerReserva,
      ObtenerServicioPorIdUseCase obtenerServicio,
      FacturaRepository facturaRepository,
      TransaccionesFactura transacciones,
      EmisorFacturas emisor) {
    this.obtenerReserva = obtenerReserva;
    this.obtenerServicio = obtenerServicio;
    this.facturaRepository = facturaRepository;
    this.transacciones = transacciones;
    this.emisor = emisor;
  }

  @Override
  public FacturaDto execute(FacturarReservaCommand input) {
    ReservaDto reserva =
        obtenerReserva.execute(new ReservaStaffCommand(input.reservaId(), input.alcance()));
    if (!COMPLETADA.equals(reserva.estado())) {
      throw new ValidationException("Solo se facturan servicios completados");
    }

    Optional<Factura> existente = facturaRepository.findByReservaId(reserva.id());
    if (existente.isPresent() && existente.get().getEstado() == EstadoFactura.ACEPTADA) {
      return FacturaMapper.toDto(existente.get());
    }
    Factura factura;
    if (existente.isPresent()) {
      UUID id = existente.get().getId();
      Optional<Factura> turno = transacciones.tomarTurnoDeEnvio(id);
      if (turno.isEmpty()) {
        // Otro envío está en curso (o ya la aceptaron): se devuelve como está, sin reenviar.
        return FacturaMapper.toDto(
            facturaRepository.findById(id).orElseThrow(() -> NotFoundException.de("Factura", id)));
      }
      factura = turno.get();
    } else {
      factura =
          transacciones.reservarNumero(
              reserva.id(),
              reserva.sucursalId(),
              Money.de(reserva.precio(), reserva.moneda()),
              input.adquirente());
    }

    DatosFiscales datos = transacciones.datosFiscales();
    ResultadoEmision resultado =
        emisor.emitir(
            new SolicitudEmision(
                datos.getNit(),
                datos.getRazonSocial(),
                datos.getResolucion(),
                factura.getPrefijo(),
                factura.getNumero(),
                factura.getCreadaEn(),
                "Servicio de lavado: " + obtenerServicio.execute(reserva.servicioId()).nombre(),
                factura.getTotales(),
                factura.getAdquirente().orElse(null)));
    return FacturaMapper.toDto(transacciones.registrar(factura.getId(), resultado));
  }
}
