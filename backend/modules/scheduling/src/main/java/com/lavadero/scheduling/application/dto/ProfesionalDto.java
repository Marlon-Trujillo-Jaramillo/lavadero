package com.lavadero.scheduling.application.dto;

import java.util.UUID;

/** Lo único que un cliente ve de un empleado al reservar: id y nombre (spec 022). */
public record ProfesionalDto(UUID id, String nombre) {}
