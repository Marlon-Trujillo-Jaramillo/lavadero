package com.lavadero.assistant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ValidadorCifrasNegocioTest {

  private static final FotoNegocio FOTO = fotoNormal();

  @Test
  void aceptaCifrasDeInsumosCitadosYConteoDeBajos() {
    var errores =
        ValidadorCifrasNegocio.errores(
            AreaNegocio.INVENTARIO,
            "Te faltan 3 insumos: cera (quedan 2 und, mínimo 5), cuchillas 40 de 50"
                + " y alcohol 0,5 de 1.",
            List.of("i1", "i2", "i5"),
            FOTO);

    assertThat(errores).isEmpty();
  }

  @Test
  void rechazaUnaCifraQueNoEstaEnLaFilaCitada() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.INVENTARIO, "Quedan 7 de cera", List.of("i1"), FOTO))
        .isNotEmpty();
  }

  @Test
  void rechazaUnaCitaQueNoExisteEnElArea() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.INVENTARIO, "La cera está baja", List.of("i9"), FOTO))
        .isNotEmpty();
  }

  @Test
  void aceptaLaSumaDeCobrosCitadosYSuConteo() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.COBROS,
                "Tienes $95.000 por facturar en 3 servicios",
                List.of("c1", "c2", "c3"),
                FOTO))
        .isEmpty();
  }

  @Test
  void aceptaLaSumaDeCobrosExpresadaEnMiles() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.COBROS, "Tienes 95 mil por facturar", List.of("c1", "c2", "c3"), FOTO))
        .isEmpty();
  }

  @Test
  void rechazaUnaSumaDeCobrosDistinta() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.COBROS,
                "Tienes $90.000 por facturar en 3 servicios",
                List.of("c1", "c2", "c3"),
                FOTO))
        .isNotEmpty();
  }

  @Test
  void comparaLasHorasComoLocalTime() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA,
                "Mañana a las 9:00 tienes Perfilado de barba",
                List.of("a5"),
                FOTO))
        .isEmpty();
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA,
                "Mañana a las 9:30 tienes Perfilado de barba",
                List.of("a5"),
                FOTO))
        .isNotEmpty();
  }

  @Test
  void rechazaTextoSinCitasCuandoElAreaTieneFilas() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA, "Todo está en orden", List.of(), FOTO))
        .isNotEmpty();
  }

  @Test
  void aceptaTextoSinCifrasConCitas() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA, "Tienes reservas activas", List.of("a5"), FOTO))
        .isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Revisa https://x.co",
        "Entra a www.x.co",
        "Escribe a pagos@x.co",
        "Mira <b>esto</b>",
        "Mira [aquí](x)"
      })
  void rechazaEnlacesCorreosYMarcado(String texto) {
    assertThat(ValidadorCifrasNegocio.errores(AreaNegocio.AGENDA, texto, List.of("a5"), FOTO))
        .isNotEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void rechazaTextoEnBlanco(String texto) {
    assertThat(ValidadorCifrasNegocio.errores(AreaNegocio.AGENDA, texto, List.of(), FOTO))
        .isNotEmpty();
  }

  @Test
  void rechazaTextoDeMasDeCuatrocientosCaracteres() {
    assertThat(ValidadorCifrasNegocio.errores(AreaNegocio.AGENDA, "a".repeat(401), List.of(), FOTO))
        .isNotEmpty();
  }

  @Test
  void aceptaCantidadesDecimalesConComa() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.INVENTARIO, "1,5 kg de talco", List.of("i3"), FOTO))
        .isEmpty();
  }

  @Test
  void exigeCitasCuandoElTextoTieneCifras() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.INVENTARIO, "Tienes 3 insumos bajos", List.of(), FOTO))
        .isNotEmpty();
  }

  @Test
  void aceptaHoraEnDoceYVeinticuatroHorasMinutosYFecha() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA,
                "Son las 15, o sea 3 y 30 minutos, del 10 de 12 de 2026.",
                List.of("a7"),
                FOTO))
        .isEmpty();
  }

  @Test
  void aceptaConteosDeFilasCitasYReservasActivasPorDia() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.AGENDA,
                "Hay 7 reservas: 3 hoy y 3 mañana; cito 5 filas.",
                List.of("a2", "a3", "a5", "a6", "a7"),
                FOTO))
        .isEmpty();
  }

  @Test
  void aceptaFechaTotalYTotalEnMilesDeUnCobro() {
    assertThat(
            ValidadorCifrasNegocio.errores(
                AreaNegocio.COBROS,
                "El 7 de 12 de 2026 fueron 30000, es decir 30 mil.",
                List.of("c1"),
                FOTO))
        .isEmpty();
  }

  @Test
  void laFotoCopiaLasListasYConservaLosTotalesReales() {
    var agenda = new ArrayList<>(List.of(FOTO.agenda().get(0)));
    var inventario = new ArrayList<>(List.of(FOTO.inventario().get(0)));
    var cobros = new ArrayList<>(List.of(FOTO.cobros().get(0)));
    var foto = new FotoNegocio(agenda, 7, inventario, 5, cobros, 3, new BigDecimal("255000"));

    agenda.clear();
    inventario.clear();
    cobros.clear();

    assertThat(foto.ids(AreaNegocio.AGENDA)).containsExactly("a1");
    assertThat(foto.ids(AreaNegocio.INVENTARIO)).containsExactly("i1");
    assertThat(foto.ids(AreaNegocio.COBROS)).containsExactly("c1");
    assertThat(foto.totalAgenda()).isEqualTo(7);
    assertThat(foto.totalInventario()).isEqualTo(5);
    assertThat(foto.totalCobros()).isEqualTo(3);
    assertThatThrownBy(() -> foto.agenda().add(FOTO.agenda().get(1)))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void laFotoConvierteListasNulasEnVaciasSinPerderLosTotales() {
    var foto = new FotoNegocio(null, 7, null, 5, null, 3, BigDecimal.ZERO);

    assertThat(foto.agenda()).isEmpty();
    assertThat(foto.inventario()).isEmpty();
    assertThat(foto.cobros()).isEmpty();
    assertThat(foto.totalAgenda()).isEqualTo(7);
    assertThat(foto.totalInventario()).isEqualTo(5);
    assertThat(foto.totalCobros()).isEqualTo(3);
  }

  private static FotoNegocio fotoNormal() {
    return new FotoNegocio(
        List.of(
            new FilaAgenda(
                "a1",
                "hoy",
                LocalDate.of(2026, 12, 9),
                LocalTime.of(8, 0),
                "Fade",
                "COMPLETADA",
                "Principal"),
            new FilaAgenda(
                "a2",
                "hoy",
                LocalDate.of(2026, 12, 9),
                LocalTime.of(10, 30),
                "Corte clásico",
                "PENDIENTE",
                "Principal"),
            new FilaAgenda(
                "a3",
                "hoy",
                LocalDate.of(2026, 12, 9),
                LocalTime.of(14, 0),
                "Corte + barba",
                "PENDIENTE",
                "Principal"),
            new FilaAgenda(
                "a4",
                "hoy",
                LocalDate.of(2026, 12, 9),
                LocalTime.of(16, 0),
                "Fade",
                "CANCELADA",
                "Principal"),
            new FilaAgenda(
                "a5",
                "mañana",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(9, 0),
                "Perfilado de barba",
                "PENDIENTE",
                "Principal"),
            new FilaAgenda(
                "a6",
                "mañana",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(11, 0),
                "Fade",
                "PENDIENTE",
                "Principal"),
            new FilaAgenda(
                "a7",
                "mañana",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(15, 30),
                "Corte niño",
                "PENDIENTE",
                "Principal")),
        7,
        List.of(
            new FilaInventario(
                "i1", "Cera para peinar", new BigDecimal("2"), new BigDecimal("5"), "und", true),
            new FilaInventario(
                "i2",
                "Cuchillas de afeitar",
                new BigDecimal("40"),
                new BigDecimal("50"),
                "und",
                true),
            new FilaInventario(
                "i3", "Talco", new BigDecimal("1.5"), new BigDecimal("1"), "kg", false),
            new FilaInventario(
                "i4",
                "Toallas desechables",
                new BigDecimal("300"),
                new BigDecimal("100"),
                "und",
                false),
            new FilaInventario(
                "i5",
                "Alcohol antiséptico",
                new BigDecimal("0.5"),
                new BigDecimal("1"),
                "L",
                true)),
        5,
        List.of(
            new FilaCobro("c1", LocalDate.of(2026, 12, 7), "Fade", new BigDecimal("30000")),
            new FilaCobro(
                "c2", LocalDate.of(2026, 12, 8), "Corte + barba", new BigDecimal("40000")),
            new FilaCobro(
                "c3", LocalDate.of(2026, 12, 8), "Corte clásico", new BigDecimal("25000"))),
        3,
        new BigDecimal("95000"));
  }
}
