package com.lavadero.assistant.domain.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Lo que el cliente quiere, ya sea que lo entienda el modelo o el motor de reglas. El servicio va
 * por nombre (nunca por id); {@code numeroReserva} cuenta desde 1 entre sus próximas reservas.
 */
public record Intencion(
    Accion accion, String servicio, LocalDate fecha, LocalTime hora, Integer numeroReserva) {

  public enum Accion {
    SERVICIOS,
    HORARIOS,
    RESERVAR,
    MIS_RESERVAS,
    CANCELAR,
    ACLARAR,
    /** Pregunta sobre políticas, pagos o cuidados: se responde con la base de conocimiento. */
    PREGUNTA,
    /**
     * Pide una recomendación o cuenta qué necesita: lo redacta el modelo con el catálogo (spec
     * 033).
     */
    CONSEJO,
    OTRA,
    /** Solo del motor de reglas (un saludo); el modelo no la tiene en su esquema. */
    SALUDO,
    /** Solo del motor de reglas ("gracias"), como {@link #SALUDO}. */
    GRACIAS;

    /** Las que entiende solo el motor de reglas: fuera del esquema JSON del modelo. */
    public boolean soloDeReglas() {
      return this == SALUDO || this == GRACIAS;
    }
  }

  public static Intencion de(Accion accion) {
    return new Intencion(accion, null, null, null, null);
  }
}
