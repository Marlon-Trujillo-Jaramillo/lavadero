package com.lavadero.assistant.application.port;

import java.util.UUID;

/**
 * Límite de llamadas a la IA por lavadero y por usuario: protege la cuota gratuita (un visitante
 * del demo no puede gastarla toda) y evita que un solo cliente deje a los demás sin IA. Si no hay
 * cupo se responde con el motor de reglas.
 */
public interface CuotaIa {

  boolean consumir(UUID tenantId, UUID usuarioId);
}
