package com.lavadero.assistant.domain.model;

/** Qué ramas usa la búsqueda. Producción usa HIBRIDA; las otras existen para medirlas (evals). */
public enum ModoBusqueda {
  TEXTO,
  VECTOR,
  HIBRIDA
}
