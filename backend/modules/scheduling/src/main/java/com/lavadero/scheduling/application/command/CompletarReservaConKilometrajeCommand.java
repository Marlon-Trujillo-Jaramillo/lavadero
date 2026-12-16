package com.lavadero.scheduling.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/** Completar una reserva anotando lo que marcaba el odómetro del vehículo (spec 032). */
public record CompletarReservaConKilometrajeCommand(
    UUID reservaId, AlcanceSucursal alcance, int kilometraje) {}
