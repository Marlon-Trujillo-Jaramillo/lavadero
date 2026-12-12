package com.lavadero.assistant.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaCobro;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PlantillasNegocioTest {

  @Test
  void usaElMensajeDeFueraDeAlcanceExacto() {
    assertThat(PlantillasNegocio.FUERA_DE_ALCANCE)
        .isEqualTo(
            "Eso no lo sé responder aquí. Para ventas, reservas o gastos por periodo,"
                + " usa Pregúntale a tus números.");
  }

  @Test
  void respondeLasTresAreasVacias() {
    var foto =
        new FotoNegocio(
            List.of(),
            0,
            List.of(insumo("i1", "Talco", "1.5", "1", false)),
            1,
            List.of(),
            0,
            BigDecimal.ZERO);

    assertThat(PlantillasNegocio.vacia(AreaNegocio.AGENDA, foto)).isTrue();
    assertThat(PlantillasNegocio.vacia(AreaNegocio.INVENTARIO, foto)).isTrue();
    assertThat(PlantillasNegocio.vacia(AreaNegocio.COBROS, foto)).isTrue();
    assertThat(PlantillasNegocio.texto(AreaNegocio.AGENDA, foto))
        .isEqualTo("No tienes reservas para hoy ni para mañana.");
    assertThat(PlantillasNegocio.texto(AreaNegocio.INVENTARIO, foto))
        .isEqualTo("No tienes insumos en su mínimo.");
    assertThat(PlantillasNegocio.texto(AreaNegocio.COBROS, foto))
        .isEqualTo("No tienes servicios pendientes por facturar.");
  }

  @Test
  void unaAgendaSoloCanceladaCuentaComoVacia() {
    var foto =
        new FotoNegocio(
            List.of(
                new FilaAgenda(
                    "a1",
                    "hoy",
                    LocalDate.of(2026, 12, 9),
                    LocalTime.of(16, 0),
                    "Fade",
                    "CANCELADA",
                    "Principal")),
            1,
            List.of(),
            0,
            List.of(),
            0,
            BigDecimal.ZERO);

    assertThat(PlantillasNegocio.vacia(AreaNegocio.AGENDA, foto)).isTrue();
    assertThat(PlantillasNegocio.texto(AreaNegocio.AGENDA, foto))
        .isEqualTo("No tienes reservas para hoy ni para mañana.");
  }

  @Test
  void agendaOmiteCanceladasFormateaEstadosYConservaElTotalRecortado() {
    var foto =
        new FotoNegocio(
            List.of(
                agenda("a1", "hoy", "08:00", "Fade", "COMPLETADA"),
                agenda("a2", "hoy", "10:30", "Corte clásico", "EN_PROGRESO"),
                agenda("a3", "hoy", "16:00", "Fade", "CANCELADA"),
                agenda("a4", "mañana", "09:00", "Perfilado de barba", "PENDIENTE")),
            7,
            List.of(),
            0,
            List.of(),
            0,
            BigDecimal.ZERO);

    assertThat(PlantillasNegocio.vacia(AreaNegocio.AGENDA, foto)).isFalse();
    assertThat(PlantillasNegocio.texto(AreaNegocio.AGENDA, foto))
        .isEqualTo(
            "Agenda: hoy tienes 2 reservas y mañana 1.\n"
                + "• Hoy 08:00 — Fade (completada)\n"
                + "• Hoy 10:30 — Corte clásico (en progreso)\n"
                + "• Mañana 09:00 — Perfilado de barba (pendiente)\n"
                + "…y 3 más.");
  }

  @Test
  void inventarioFiltraBajosYFormateaLasCantidadesDecimales() {
    var foto =
        new FotoNegocio(
            List.of(),
            0,
            List.of(
                insumo("i1", "Cera para peinar", "2.00", "5.00", true),
                insumo("i2", "Talco", "1.50", "1.00", true),
                insumo("i3", "Alcohol antiséptico", "0.5", "1", true),
                insumo("i4", "Cuchillas de afeitar", "40.00", "50.00", true),
                insumo("i5", "Toallas desechables", "300", "100", false)),
            5,
            List.of(),
            0,
            BigDecimal.ZERO);

    assertThat(PlantillasNegocio.vacia(AreaNegocio.INVENTARIO, foto)).isFalse();
    assertThat(PlantillasNegocio.texto(AreaNegocio.INVENTARIO, foto))
        .isEqualTo(
            "Por comprar (4):\n"
                + "• Cera para peinar: quedan 2 und (mínimo 5)\n"
                + "• Talco: quedan 1,5 kg (mínimo 1)\n"
                + "• Alcohol antiséptico: quedan 0,5 L (mínimo 1)\n"
                + "• Cuchillas de afeitar: quedan 40 und (mínimo 50)");
  }

  @Test
  void cobrosUsaElConteoYLaSumaRealesAunqueLaListaVengaRecortada() {
    var foto =
        new FotoNegocio(
            List.of(),
            0,
            List.of(),
            0,
            List.of(
                cobro("c1", "2026-12-07", "Fade", "30000"),
                cobro("c2", "2026-12-08", "Corte + barba", "40000"),
                cobro("c3", "2026-12-08", "Corte clásico", "25000")),
            8,
            new BigDecimal("255000"));

    assertThat(PlantillasNegocio.vacia(AreaNegocio.COBROS, foto)).isFalse();
    assertThat(PlantillasNegocio.texto(AreaNegocio.COBROS, foto))
        .isEqualTo(
            "Por facturar: 8 servicios por $255.000.\n"
                + "• 7 de diciembre — Fade: $30.000\n"
                + "• 8 de diciembre — Corte + barba: $40.000\n"
                + "• 8 de diciembre — Corte clásico: $25.000\n"
                + "…y 5 más.");
  }

  @Test
  void cobrosMuestraPocasFilasYDiceCuantasFaltan() {
    var cobros =
        IntStream.rangeClosed(1, 12)
            .mapToObj(i -> cobro("c" + i, "2026-12-07", "Fade", "30000"))
            .toList();
    var foto = new FotoNegocio(List.of(), 0, List.of(), 0, cobros, 12, new BigDecimal("360000"));

    assertThat(PlantillasNegocio.texto(AreaNegocio.COBROS, foto))
        .startsWith("Por facturar: 12 servicios por $360.000.\n")
        .endsWith("\n…y 2 más.")
        .hasLineCount(12);
  }

  private static FilaAgenda agenda(
      String id, String dia, String hora, String servicio, String estado) {
    LocalDate fecha = dia.equals("hoy") ? LocalDate.of(2026, 12, 9) : LocalDate.of(2026, 12, 10);
    return new FilaAgenda(id, dia, fecha, LocalTime.parse(hora), servicio, estado, "Principal");
  }

  private static FilaInventario insumo(
      String id, String nombre, String cantidad, String minimo, boolean bajoMinimo) {
    return new FilaInventario(
        id, nombre, new BigDecimal(cantidad), new BigDecimal(minimo), unidad(nombre), bajoMinimo);
  }

  private static String unidad(String nombre) {
    if (nombre.equals("Talco")) {
      return "kg";
    }
    if (nombre.equals("Alcohol antiséptico")) {
      return "L";
    }
    return "und";
  }

  private static FilaCobro cobro(String id, String fecha, String servicio, String total) {
    return new FilaCobro(id, LocalDate.parse(fecha), servicio, new BigDecimal(total));
  }
}
