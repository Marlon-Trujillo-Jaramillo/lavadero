package com.lavadero.assistant.application.port;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Lo que el cliente quiere, ya sea que lo entienda el modelo o el motor de reglas. El servicio va
 * por nombre (nunca por id); {@code numeroReserva} cuenta desde 1 entre sus próximas reservas.
 */
public record Intencion(
    Accion accion, String servicio, LocalDate fecha, LocalTime hora, Integer numeroReserva) {

  public enum Accion {
    SERVICIOS("servicios"),
    HORARIOS("horarios"),
    RESERVAR("reservar"),
    MIS_RESERVAS("mis_reservas"),
    CANCELAR("cancelar"),
    ACLARAR("aclarar"),
    OTRA("otra"),
    /** Solo del motor de reglas (un saludo); el modelo no la tiene en su esquema. */
    SALUDO("saludo");

    private final String clave;

    Accion(String clave) {
      this.clave = clave;
    }

    public String clave() {
      return clave;
    }

    /** Las acciones que el modelo puede elegir, en el orden del esquema. */
    public static List<Accion> delModelo() {
      return Arrays.stream(values()).filter(a -> a != SALUDO).toList();
    }

    public static Optional<Accion> delModelo(String clave) {
      return delModelo().stream().filter(a -> a.clave.equals(clave)).findFirst();
    }
  }

  public static Intencion de(Accion accion) {
    return new Intencion(accion, null, null, null, null);
  }
}
