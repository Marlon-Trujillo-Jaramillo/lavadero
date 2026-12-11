package com.lavadero.assistant.domain.model;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** Comprueba que cada cifra redactada salga de las filas citadas o de sus conteos reales. */
public final class ValidadorCifrasNegocio {

  private static final BigDecimal MIL = BigDecimal.valueOf(1000);
  private static final Pattern CIFRAS = Pattern.compile("\\d+(?:[.,:]\\d+)*");
  private static final Pattern MILES = Pattern.compile("\\d{1,3}(\\.\\d{3})+");
  // El texto se muestra tal cual al dueño: nada de enlaces, correos ni marcado.
  private static final Pattern ENLACE_O_MARCADO =
      Pattern.compile("(?i)https?://|www\\.|@|<|\\]\\(");

  private ValidadorCifrasNegocio() {}

  public static List<String> errores(
      AreaNegocio area, String texto, List<String> citas, FotoNegocio foto) {
    List<String> errores = new ArrayList<>();
    if (texto == null || texto.isBlank()) {
      errores.add("El texto está vacío.");
    } else if (texto.length() > 400) {
      errores.add("El texto supera 400 caracteres.");
    }

    if (texto != null && ENLACE_O_MARCADO.matcher(texto).find()) {
      errores.add("El texto trae enlaces, correos o marcado.");
    }

    List<String> citasRecibidas = citas == null ? List.of() : citas;
    List<String> ids = foto.ids(area);
    if (citasRecibidas.isEmpty() && !ids.isEmpty()) {
      errores.add("La respuesta no cita ninguna fila.");
    }
    List<String> citasValidas = citasRecibidas.stream().filter(ids::contains).toList();
    citasRecibidas.stream()
        .filter(cita -> !ids.contains(cita))
        .forEach(cita -> errores.add("Cita desconocida: " + cita));

    List<String> tokens =
        CIFRAS.matcher(texto == null ? "" : texto).results().map(MatchResult::group).toList();

    List<BigDecimal> permitidas = cifrasPermitidas(area, citasValidas, foto);
    List<FilaAgenda> agendaCitada = agendaCitada(foto, citasValidas);
    tokens.forEach(
        token -> {
          if (token.contains(":")) {
            if (!horaPermitida(token, agendaCitada)) {
              errores.add("Hora no permitida: " + token);
            }
          } else {
            BigDecimal cifra = cifra(token);
            if (cifra == null || permitidas.stream().noneMatch(valor -> igual(valor, cifra))) {
              errores.add("Cifra no permitida: " + token);
            }
          }
        });
    return List.copyOf(errores);
  }

  private static List<BigDecimal> cifrasPermitidas(
      AreaNegocio area, List<String> citas, FotoNegocio foto) {
    List<BigDecimal> valores = new ArrayList<>();
    agregar(valores, citas.size());
    switch (area) {
      case AGENDA -> agregarAgenda(valores, citas, foto);
      case INVENTARIO -> agregarInventario(valores, citas, foto);
      case COBROS -> agregarCobros(valores, citas, foto);
    }
    return valores;
  }

  private static void agregarAgenda(
      List<BigDecimal> valores, List<String> citas, FotoNegocio foto) {
    agregar(valores, foto.agenda().size());
    agregar(valores, foto.totalAgenda());
    agregar(valores, activas(foto, "hoy"));
    agregar(valores, activas(foto, "mañana"));
    agendaCitada(foto, citas)
        .forEach(
            fila -> {
              agregar(valores, fila.fecha().getDayOfMonth());
              agregar(valores, fila.fecha().getMonthValue());
              agregar(valores, fila.fecha().getYear());
              agregar(valores, fila.hora().getHour());
              int horaDoce = fila.hora().getHour() % 12;
              agregar(valores, horaDoce == 0 ? 12 : horaDoce);
              if (fila.hora().getMinute() != 0) {
                agregar(valores, fila.hora().getMinute());
              }
            });
  }

  private static void agregarInventario(
      List<BigDecimal> valores, List<String> citas, FotoNegocio foto) {
    agregar(valores, foto.inventario().size());
    agregar(valores, foto.totalInventario());
    agregar(valores, foto.inventario().stream().filter(FilaInventario::bajoMinimo).count());
    foto.inventario().stream()
        .filter(fila -> citas.contains(fila.id()))
        .forEach(
            fila -> {
              valores.add(fila.cantidad());
              valores.add(fila.minimo());
            });
  }

  private static void agregarCobros(
      List<BigDecimal> valores, List<String> citas, FotoNegocio foto) {
    agregar(valores, foto.cobros().size());
    agregar(valores, foto.totalCobros());
    List<FilaCobro> citados =
        foto.cobros().stream().filter(fila -> citas.contains(fila.id())).toList();
    citados.forEach(
        fila -> {
          valores.add(fila.total());
          valores.add(fila.total().divide(MIL));
          agregar(valores, fila.fecha().getDayOfMonth());
          agregar(valores, fila.fecha().getMonthValue());
          agregar(valores, fila.fecha().getYear());
        });
    BigDecimal suma =
        citados.stream().map(FilaCobro::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    valores.add(suma);
    valores.add(suma.divide(MIL));
  }

  private static List<FilaAgenda> agendaCitada(FotoNegocio foto, List<String> citas) {
    return foto.agenda().stream().filter(fila -> citas.contains(fila.id())).toList();
  }

  private static long activas(FotoNegocio foto, String dia) {
    return foto.agenda().stream()
        .filter(fila -> !"CANCELADA".equals(fila.estado()) && fila.dia().equals(dia))
        .count();
  }

  private static void agregar(List<BigDecimal> valores, long valor) {
    valores.add(BigDecimal.valueOf(valor));
  }

  private static boolean igual(BigDecimal permitida, BigDecimal escrita) {
    return permitida.compareTo(escrita) == 0;
  }

  private static BigDecimal cifra(String token) {
    String normalizado =
        MILES.matcher(token).matches() ? token.replace(".", "") : token.replace(',', '.');
    try {
      return new BigDecimal(normalizado);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static boolean horaPermitida(String token, List<FilaAgenda> citadas) {
    String[] partes = token.split(":");
    if (partes.length != 2) {
      return false;
    }
    try {
      LocalTime hora = LocalTime.of(Integer.parseInt(partes[0]), Integer.parseInt(partes[1]));
      return citadas.stream().map(FilaAgenda::hora).anyMatch(hora::equals);
    } catch (DateTimeException | NumberFormatException e) {
      return false;
    }
  }
}
