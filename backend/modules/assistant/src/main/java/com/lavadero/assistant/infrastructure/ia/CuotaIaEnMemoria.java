package com.lavadero.assistant.infrastructure.ia;

import com.lavadero.assistant.application.port.CuotaIa;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Ventana fija de un minuto por lavadero y por usuario, en memoria (una sola instancia del
 * backend). Primero se mira el cupo del usuario: quien ya gastó el suyo no consume el del lavadero.
 * Al cambiar de minuto se borran las ventanas viejas, así el mapa no crece sin fin. Con varias
 * instancias habría que moverlo a Redis.
 */
@Component
public class CuotaIaEnMemoria implements CuotaIa {

  private final int maxPorMinuto;
  private final int maxPorUsuario;
  private final Clock reloj;
  private final Map<UUID, Ventana> porLavadero = new ConcurrentHashMap<>();
  private final Map<UUID, Ventana> porUsuario = new ConcurrentHashMap<>();
  private volatile long ultimaPurga;

  public CuotaIaEnMemoria(AsistenteIaProperties propiedades, Clock reloj) {
    this.maxPorMinuto = propiedades.maxPorMinuto();
    this.maxPorUsuario = propiedades.maxPorUsuario();
    this.reloj = reloj;
  }

  @Override
  public boolean consumir(UUID tenantId, UUID usuarioId) {
    long minuto = reloj.millis() / 60_000;
    purgarSiCambioElMinuto(minuto);
    return sumar(porUsuario, usuarioId, minuto) <= maxPorUsuario
        && sumar(porLavadero, tenantId, minuto) <= maxPorMinuto;
  }

  int ventanasActivas() {
    return porLavadero.size() + porUsuario.size();
  }

  private static int sumar(Map<UUID, Ventana> ventanas, UUID id, long minuto) {
    return ventanas
        .compute(
            id,
            (clave, actual) ->
                actual == null || actual.minuto() != minuto
                    ? new Ventana(minuto, 1)
                    : new Ventana(minuto, actual.usadas() + 1))
        .usadas();
  }

  private void purgarSiCambioElMinuto(long minuto) {
    if (minuto != ultimaPurga) {
      ultimaPurga = minuto;
      porLavadero.values().removeIf(v -> v.minuto() < minuto);
      porUsuario.values().removeIf(v -> v.minuto() < minuto);
    }
  }

  private record Ventana(long minuto, int usadas) {}
}
