package com.lavadero.messaging;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Hora de la última petición a la API, en memoria. Con {@code lavadero.mensajeria.reposo-tras}
 * mayor que cero, los trabajos de fondo dejan de consultar la base cuando nadie usa la API, para
 * que una base que se suspende sola (Neon, en el demo) pueda dormir (spec 034). En cero, el valor
 * por defecto, nunca hay reposo. El arranque cuenta como actividad.
 */
@Component
public class ActividadReciente {

  private final Clock reloj;
  private final Duration reposoTras;
  private volatile Instant ultima;

  public ActividadReciente(
      Clock reloj, @Value("${lavadero.mensajeria.reposo-tras:PT0S}") Duration reposoTras) {
    this.reloj = reloj;
    this.reposoTras = reposoTras;
    this.ultima = reloj.instant();
  }

  public void registrar() {
    ultima = reloj.instant();
  }

  public boolean enReposo() {
    return reposoTras.isPositive() && ultima.plus(reposoTras).isBefore(reloj.instant());
  }

  public boolean huboDesde(Instant momento) {
    return !ultima.isBefore(momento);
  }
}
