package com.lavadero.scheduling.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/** Corregir el kilometraje mal digitado al completar una reserva (spec 035). */
public record CorregirKilometrajeCommand(
    UUID reservaId, AlcanceSucursal alcance, int kilometraje) {}
