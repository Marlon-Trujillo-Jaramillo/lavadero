package com.lavadero.scheduling.domain.repository;

import com.lavadero.scheduling.domain.model.ContactoAvisos;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Consulta de solo lectura del contacto de clientes para avisarles de sus reservas. Los datos viven
 * en {@code usuario} (otro módulo), así que se leen por SQL directo, igual que el CRM. RLS acota
 * todo al tenant actual: un id de otro lavadero simplemente no aparece en el resultado.
 */
public interface ContactoClienteRepository {

  /**
   * Nombre de cada cliente y su celular solo si aceptó avisos por WhatsApp. Los ids que no existen
   * en el tenant actual no aparecen en el mapa.
   */
  Map<UUID, ContactoAvisos> contactosParaAvisos(Collection<UUID> clienteIds);
}
