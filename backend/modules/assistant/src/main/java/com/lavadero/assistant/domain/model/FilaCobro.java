package com.lavadero.assistant.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Servicio completado que todavía falta por facturar. */
public record FilaCobro(String id, LocalDate fecha, String servicio, BigDecimal total) {}
