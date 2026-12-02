package com.lavadero.invoicing.application.usecase;

import com.lavadero.invoicing.application.dto.DatosFiscalesDto;
import com.lavadero.invoicing.application.dto.FacturaDto;
import com.lavadero.invoicing.domain.model.DatosFiscales;
import com.lavadero.invoicing.domain.model.Factura;

final class FacturaMapper {

  private FacturaMapper() {}

  static FacturaDto toDto(Factura f) {
    return new FacturaDto(
        f.getId(),
        f.getReservaId(),
        f.getSucursalId(),
        f.numeroCompleto(),
        f.getEstado().name(),
        f.getCufe().orElse(null),
        f.getPdfUrl().orElse(null),
        f.getMotivo().orElse(null),
        f.getTotales().subtotal().monto(),
        f.getTotales().iva().monto(),
        f.getTotales().total().monto(),
        f.getTotales().total().moneda().getCurrencyCode(),
        f.getAdquirente()
            .map(a -> a.nombre() + " · " + a.tipoDocumento() + " " + a.documento())
            .orElse(null),
        f.getCreadaEn());
  }

  static DatosFiscalesDto toDto(DatosFiscales d) {
    return new DatosFiscalesDto(
        d.getNit(),
        d.getRazonSocial(),
        d.getResolucion(),
        d.getPrefijo(),
        d.getRangoDesde(),
        d.getRangoHasta(),
        d.getSiguienteNumero(),
        d.numerosDisponibles(),
        d.getPorcentajeIva());
  }
}
