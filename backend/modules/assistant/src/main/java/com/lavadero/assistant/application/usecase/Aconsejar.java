package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.domain.model.MensajeChat;
import java.util.List;

/** Recomienda servicios del catálogo según lo que cuenta el cliente (spec 033). */
@FunctionalInterface
public interface Aconsejar {

  /**
   * @param historial la conversación ya filtrada por firma (para entender el contexto)
   * @param conIa si se puede llamar al modelo; sin él responde una plantilla con el catálogo
   */
  String aconsejar(String mensaje, List<MensajeChat> historial, boolean conIa);
}
