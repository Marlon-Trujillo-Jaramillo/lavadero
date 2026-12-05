package com.lavadero.scheduling.domain.model;

import com.lavadero.tenant.domain.model.Vertical;

/**
 * Tareas estándar de un servicio, según la vertical. Lista fija (no configurable por tenant) en
 * esta fase — ver docs/specs/006-checklist-incidencias.md para el porqué de no modelar plantillas
 * por tenant todavía (YAGNI hasta que un tenant real lo pida).
 */
public enum ChecklistItemTipo {
  EXTERIOR_LAVADO("Exterior lavado", Vertical.LAVADERO),
  INTERIOR_ASPIRADO("Interior aspirado", Vertical.LAVADERO),
  LLANTAS("Llantas", Vertical.LAVADERO),
  SECADO("Secado", Vertical.LAVADERO),
  AROMATIZANTE("Aromatizante", Vertical.LAVADERO),
  CONSULTA_ESTILO("Consulta de estilo", Vertical.BARBERIA),
  CORTE("Corte", Vertical.BARBERIA),
  BARBA("Barba y perfilado", Vertical.BARBERIA),
  LAVADO_PEINADO("Lavado y peinado", Vertical.BARBERIA),
  ESTACION_LIMPIA("Estación desinfectada", Vertical.BARBERIA);

  private final String label;
  private final Vertical vertical;

  ChecklistItemTipo(String label, Vertical vertical) {
    this.label = label;
    this.vertical = vertical;
  }

  public String getLabel() {
    return label;
  }

  public Vertical getVertical() {
    return vertical;
  }
}
