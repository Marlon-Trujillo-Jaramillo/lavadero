package com.lavadero.assistant.domain.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Datos acotados que ve un trabajador; los totales y la suma no dependen del recorte de las listas.
 */
public record FotoNegocio(
    List<FilaAgenda> agenda,
    int totalAgenda,
    List<FilaInventario> inventario,
    int totalInventario,
    List<FilaCobro> cobros,
    int totalCobros,
    BigDecimal sumaCobros) {

  public FotoNegocio {
    agenda = copia(agenda);
    inventario = copia(inventario);
    cobros = copia(cobros);
  }

  public boolean cobrosRecortados() {
    return totalCobros > cobros.size();
  }

  public List<String> ids(AreaNegocio area) {
    return switch (area) {
      case AGENDA -> agenda.stream().map(FilaAgenda::id).toList();
      case INVENTARIO -> inventario.stream().map(FilaInventario::id).toList();
      case COBROS -> cobros.stream().map(FilaCobro::id).toList();
    };
  }

  private static <T> List<T> copia(List<T> filas) {
    return filas == null ? List.of() : List.copyOf(filas);
  }
}
