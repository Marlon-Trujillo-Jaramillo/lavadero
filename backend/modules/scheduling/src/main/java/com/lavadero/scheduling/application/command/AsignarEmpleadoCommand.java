package com.lavadero.scheduling.application.command;

import com.lavadero.shared.security.AlcanceSucursal;
import java.util.UUID;

/** Reasignar (o quitar, {@code empleadoId} nulo) el empleado de una reserva — solo admins. */
public record AsignarEmpleadoCommand(UUID reservaId, UUID empleadoId, AlcanceSucursal alcance) {}
