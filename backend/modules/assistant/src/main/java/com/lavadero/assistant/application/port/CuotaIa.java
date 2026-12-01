package com.lavadero.assistant.application.port;

import java.util.UUID;

/**
 * Límite de llamadas a la IA por lavadero: protege la cuota gratuita (un visitante del demo no
 * puede gastarla toda). Si no hay cupo se responde con el motor de reglas.
 */
public interface CuotaIa {

  boolean consumir(UUID tenantId);
}
