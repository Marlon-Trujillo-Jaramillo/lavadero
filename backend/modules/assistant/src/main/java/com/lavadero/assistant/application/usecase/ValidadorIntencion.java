package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.model.Intencion;
import com.lavadero.assistant.domain.model.Intencion.Accion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import org.springframework.stereotype.Component;

/**
 * Lo que el esquema JSON no puede garantizar de una {@link Intencion} del modelo. Devuelve los
 * errores concretos en texto: son lo que se le manda al modelo en el reintento. Sin lógica de
 * Spring: solo es un bean para inyectarlo.
 */
@Component
public class ValidadorIntencion {

  static final int DIAS_MAX = 60;
  static final LocalTime HORA_MIN = LocalTime.of(5, 0);
  static final LocalTime HORA_MAX = LocalTime.of(22, 0);

  private final Clock reloj;

  public ValidadorIntencion(Clock reloj) {
    this.reloj = reloj;
  }

  /**
   * @param nombresServicios el catálogo del negocio, por nombre
   * @param reservasProximas cuántas reservas próximas tiene el cliente; solo se consulta al
   *     cancelar con un número
   */
  public List<String> validar(
      Intencion intencion, List<String> nombresServicios, IntSupplier reservasProximas) {
    List<String> errores = new ArrayList<>();
    if (intencion.accion() == null) {
      errores.add("Falta la acción.");
      return errores;
    }
    if (intencion.servicio() != null
        && nombresServicios.stream().noneMatch(n -> n.equalsIgnoreCase(intencion.servicio()))) {
      errores.add(
          "El servicio \"%s\" no existe. Los servicios son: %s."
              .formatted(intencion.servicio(), String.join(", ", nombresServicios)));
    }
    LocalDateTime ahora = LocalDateTime.now(reloj.withZone(FormatoAsistente.ZONA));
    validarFecha(intencion.fecha(), ahora.toLocalDate(), errores);
    validarHora(intencion, ahora, errores);
    if (intencion.accion() == Accion.CANCELAR && intencion.numeroReserva() != null) {
      int total = reservasProximas.getAsInt();
      if (intencion.numeroReserva() < 1 || intencion.numeroReserva() > total) {
        errores.add(
            "La reserva número %d no existe: el cliente tiene %d reservas próximas."
                .formatted(intencion.numeroReserva(), total));
      }
    }
    if (intencion.accion() == Accion.RESERVAR) {
      if (intencion.servicio() == null) {
        errores.add("Para reservar falta el servicio.");
      }
      if (intencion.fecha() == null) {
        errores.add("Para reservar falta la fecha.");
      }
      if (intencion.hora() == null) {
        errores.add("Para reservar falta la hora.");
      }
    }
    return errores;
  }

  private static void validarFecha(LocalDate fecha, LocalDate hoy, List<String> errores) {
    if (fecha == null) {
      return;
    }
    if (fecha.isBefore(hoy)) {
      errores.add("La fecha %s ya pasó; hoy es %s.".formatted(fecha, hoy));
    } else if (fecha.isAfter(hoy.plusDays(DIAS_MAX))) {
      errores.add(
          "La fecha %s está a más de %d días; solo se reserva hasta el %s."
              .formatted(fecha, DIAS_MAX, hoy.plusDays(DIAS_MAX)));
    }
  }

  private static void validarHora(Intencion intencion, LocalDateTime ahora, List<String> errores) {
    LocalTime hora = intencion.hora();
    if (hora == null) {
      return;
    }
    if (hora.isBefore(HORA_MIN) || hora.isAfter(HORA_MAX)) {
      errores.add("La hora %s está fuera del horario (05:00 a 22:00).".formatted(hora));
    } else if (ahora.toLocalDate().equals(intencion.fecha())
        && !hora.isAfter(ahora.toLocalTime())) {
      errores.add(
          "La hora %s de hoy ya pasó; ahora son las %s."
              .formatted(hora, ahora.toLocalTime().withSecond(0).withNano(0)));
    }
  }
}
