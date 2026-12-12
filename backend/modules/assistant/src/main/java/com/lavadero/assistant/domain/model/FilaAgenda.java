package com.lavadero.assistant.domain.model;

import java.time.LocalDate;
import java.time.LocalTime;

/** Reserva resumida para el asistente, sin datos personales del cliente. */
public record FilaAgenda(
    String id,
    String dia,
    LocalDate fecha,
    LocalTime hora,
    String servicio,
    String estado,
    String sucursal) {}
