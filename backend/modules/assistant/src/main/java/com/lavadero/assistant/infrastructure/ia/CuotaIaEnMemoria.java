package com.lavadero.assistant.infrastructure.ia;

import com.lavadero.assistant.application.port.CuotaIa;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Ventana fija de un minuto por lavadero, en memoria (una sola instancia del backend). Suficiente
 * para que un visitante del demo no agote la cuota gratuita del modelo; con varias instancias
 * habría que moverlo a Redis.
 */
@Component
public class CuotaIaEnMemoria implements CuotaIa {

  private final int maxPorMinuto;
  private final Clock reloj;
  private final Map<UUID, Ventana> ventanas = new ConcurrentHashMap<>();

  public CuotaIaEnMemoria(AsistenteIaProperties propiedades, Clock reloj) {
    this.maxPorMinuto = propiedades.maxPorMinuto();
    this.reloj = reloj;
  }

  @Override
  public boolean consumir(UUID tenantId) {
    long minuto = reloj.millis() / 60_000;
    Ventana ventana =
        ventanas.compute(
            tenantId,
            (id, actual) ->
                actual == null || actual.minuto() != minuto
                    ? new Ventana(minuto, 1)
                    : new Ventana(minuto, actual.usadas() + 1));
    return ventana.usadas() <= maxPorMinuto;
  }

  private record Ventana(long minuto, int usadas) {}
}
