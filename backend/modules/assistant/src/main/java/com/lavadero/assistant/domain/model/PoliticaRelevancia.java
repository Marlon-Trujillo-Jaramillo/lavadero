package com.lavadero.assistant.domain.model;

import java.util.List;

/**
 * Decide qué fragmentos recuperados sirven de verdad. La búsqueda siempre devuelve "los más
 * parecidos", aunque nada se parezca; sin este filtro el asistente respondería "¿hacen cambio de
 * aceite?" con la política de cancelación. Un fragmento sirve si su similitud coseno llega a {@code
 * similitudMinima} o si la búsqueda por texto le da al menos {@code rangoTextoMinimo}. Los dos
 * umbrales salen de las evals de recuperación (docs/evals/conocimiento), no de intuición.
 */
public record PoliticaRelevancia(double similitudMinima, double rangoTextoMinimo) {

  public List<FragmentoRecuperado> relevantes(List<FragmentoRecuperado> candidatos, int maximo) {
    return candidatos.stream().filter(this::sirve).limit(maximo).toList();
  }

  public boolean sirve(FragmentoRecuperado f) {
    return (f.similitud() != null && f.similitud() >= similitudMinima)
        || (f.rangoTexto() != null && f.rangoTexto() >= rangoTextoMinimo);
  }
}
