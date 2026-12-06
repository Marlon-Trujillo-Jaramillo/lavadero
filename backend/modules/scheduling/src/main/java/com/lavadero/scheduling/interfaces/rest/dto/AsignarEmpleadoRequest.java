package com.lavadero.scheduling.interfaces.rest.dto;

import java.util.UUID;

/** {@code empleadoId} nulo deja la reserva sin asignar. */
public record AsignarEmpleadoRequest(UUID empleadoId) {}
