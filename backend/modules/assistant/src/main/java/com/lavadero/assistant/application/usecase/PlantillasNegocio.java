package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Respuestas deterministas con las mismas cifras que recibe el trabajador de cada área. */
public final class PlantillasNegocio {

  public static final String FUERA_DE_ALCANCE =
      "Eso no lo sé responder aquí. Para ventas, reservas o gastos por periodo,"
          + " usa Pregúntale a tus números.";

  /** Con más filas la tarjeta se vuelve una lista larga; el detalle está en Facturación. */
  private static final int MAX_COBROS = 10;

  private static final Locale ESPANOL = Locale.forLanguageTag("es-CO");
  private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
  private static final DateTimeFormatter DIA_Y_MES =
      DateTimeFormatter.ofPattern("d 'de' MMMM", ESPANOL);

  private PlantillasNegocio() {}

  public static String texto(AreaNegocio area, FotoNegocio foto) {
    return switch (area) {
      case AGENDA -> agenda(foto);
      case INVENTARIO -> inventario(foto);
      case COBROS -> cobros(foto);
    };
  }

  public static boolean vacia(AreaNegocio area, FotoNegocio foto) {
    return switch (area) {
      case AGENDA -> foto.agenda().stream().noneMatch(PlantillasNegocio::activa);
      case INVENTARIO -> foto.inventario().stream().noneMatch(FilaInventario::bajoMinimo);
      case COBROS -> foto.cobros().isEmpty();
    };
  }

  private static String agenda(FotoNegocio foto) {
    if (vacia(AreaNegocio.AGENDA, foto)) {
      return "No tienes reservas para hoy ni para mañana.";
    }
    StringBuilder texto =
        new StringBuilder(
            "Agenda: hoy tienes "
                + activas(foto, "hoy")
                + " reservas y mañana "
                + activas(foto, "mañana")
                + ".");
    foto.agenda().stream()
        .filter(PlantillasNegocio::activa)
        .forEach(
            fila ->
                texto
                    .append("\n• ")
                    .append(fila.dia().equals("hoy") ? "Hoy" : "Mañana")
                    .append(" ")
                    .append(HORA.format(fila.hora()))
                    .append(" — ")
                    .append(fila.servicio())
                    .append(" (")
                    .append(fila.estado().toLowerCase(ESPANOL).replace('_', ' '))
                    .append(")"));
    if (foto.totalAgenda() > foto.agenda().size()) {
      texto.append("\n…y ").append(foto.totalAgenda() - foto.agenda().size()).append(" más.");
    }
    return texto.toString();
  }

  private static long activas(FotoNegocio foto, String dia) {
    return foto.agenda().stream().filter(fila -> activa(fila) && fila.dia().equals(dia)).count();
  }

  private static boolean activa(FilaAgenda fila) {
    return !"CANCELADA".equals(fila.estado());
  }

  private static String inventario(FotoNegocio foto) {
    var bajos = foto.inventario().stream().filter(FilaInventario::bajoMinimo).toList();
    if (bajos.isEmpty()) {
      return "No tienes insumos en su mínimo.";
    }
    StringBuilder texto = new StringBuilder("Por comprar (").append(bajos.size()).append("):");
    bajos.forEach(
        fila ->
            texto
                .append("\n• ")
                .append(fila.insumo())
                .append(": quedan ")
                .append(numero(fila.cantidad()))
                .append(" ")
                .append(fila.unidad())
                .append(" (mínimo ")
                .append(numero(fila.minimo()))
                .append(")"));
    return texto.toString();
  }

  private static String cobros(FotoNegocio foto) {
    if (foto.cobros().isEmpty()) {
      return "No tienes servicios pendientes por facturar.";
    }
    StringBuilder texto =
        new StringBuilder(
            "Por facturar: "
                + foto.totalCobros()
                + " servicios por "
                + FormatoAsistente.precio(foto.sumaCobros())
                + ".");
    foto.cobros().stream()
        .limit(MAX_COBROS)
        .forEach(
            fila ->
                texto
                    .append("\n• ")
                    .append(DIA_Y_MES.format(fila.fecha()))
                    .append(" — ")
                    .append(fila.servicio())
                    .append(": ")
                    .append(FormatoAsistente.precio(fila.total())));
    int mostrados = Math.min(foto.cobros().size(), MAX_COBROS);
    if (foto.totalCobros() > mostrados) {
      texto.append("\n…y ").append(foto.totalCobros() - mostrados).append(" más.");
    }
    return texto.toString();
  }

  private static String numero(BigDecimal valor) {
    return valor.stripTrailingZeros().toPlainString().replace('.', ',');
  }
}
