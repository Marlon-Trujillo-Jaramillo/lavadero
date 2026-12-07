package com.lavadero.assistant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class FragmentadorTest {

  private final Fragmentador fragmentador = new Fragmentador();

  @Test
  void cadaParrafoCortoEsUnFragmentoConEspaciosColapsados() {
    List<String> fragmentos =
        fragmentador.fragmentar("Primer   párrafo\ncon salto.\n\n  \n\nSegundo párrafo.  ");

    assertThat(fragmentos).containsExactly("Primer párrafo con salto.", "Segundo párrafo.");
  }

  @Test
  void unParrafoLargoSeParteEnOracionesSinPasarDelMaximo() {
    String oracion = String.join(" ", Collections.nCopies(30, "palabra")) + ".";
    String parrafo = String.join(" ", Collections.nCopies(5, oracion)); // 150 palabras

    List<String> fragmentos = fragmentador.fragmentar(parrafo);

    assertThat(fragmentos).hasSize(2);
    assertThat(fragmentos).allSatisfy(f -> assertThat(palabras(f)).isLessThanOrEqualTo(90));
    assertThat(String.join(" ", fragmentos)).isEqualTo(parrafo);
  }

  @Test
  void unaOracionDeMasDeNoventaPalabrasSeParteEnBloques() {
    String larga = String.join(" ", Collections.nCopies(200, "x"));

    List<String> fragmentos = fragmentador.fragmentar(larga);

    assertThat(fragmentos).extracting(Fragmentador::palabras).containsExactly(90, 90, 20);
  }

  @Test
  void contenidoVacioNoDaFragmentos() {
    assertThat(fragmentador.fragmentar("  \n\n ")).isEmpty();
  }

  @Test
  void elTextoQueSeVectorizaLlevaElTitulo() {
    assertThat(Fragmentador.paraVector("Política de cancelación", "Puedes cancelar."))
        .isEqualTo("Política de cancelación: Puedes cancelar.");
  }

  private static int palabras(String texto) {
    return Fragmentador.palabras(texto);
  }
}
