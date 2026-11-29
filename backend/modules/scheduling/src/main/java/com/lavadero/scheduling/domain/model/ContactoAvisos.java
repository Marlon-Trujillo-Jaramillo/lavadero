package com.lavadero.scheduling.domain.model;

/**
 * Datos del cliente que el staff necesita para avisarle de su reserva (spec 015). {@code telefono}
 * es {@code null} salvo que el cliente haya aceptado recibir avisos por WhatsApp: sin
 * consentimiento el celular nunca sale de la base de datos hacia la agenda.
 */
public record ContactoAvisos(String nombre, String telefono) {}
