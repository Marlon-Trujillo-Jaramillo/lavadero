package com.lavadero.scheduling.infrastructure.persistence;

import com.lavadero.scheduling.domain.model.ContactoAvisos;
import com.lavadero.scheduling.domain.repository.ContactoClienteRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * El celular se filtra en la propia consulta ({@code case when acepta_whatsapp}): sin
 * consentimiento la columna ni siquiera llega a la aplicación. Corre en la transacción del caso de
 * uso, así que RLS aplica igual que con JPA.
 */
@Repository
class ContactoClienteRepositoryAdapter implements ContactoClienteRepository {

  private static final String SQL_CONTACTOS =
      """
      select id, nombre, case when acepta_whatsapp then telefono end as telefono
      from usuario
      where id in (:ids)
      """;

  private final NamedParameterJdbcTemplate jdbc;

  ContactoClienteRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Map<UUID, ContactoAvisos> contactosParaAvisos(Collection<UUID> clienteIds) {
    Map<UUID, ContactoAvisos> contactos = new HashMap<>();
    if (clienteIds.isEmpty()) {
      return contactos;
    }
    jdbc.query(
        SQL_CONTACTOS,
        new MapSqlParameterSource("ids", clienteIds),
        rs -> {
          contactos.put(
              rs.getObject("id", UUID.class),
              new ContactoAvisos(rs.getString("nombre"), rs.getString("telefono")));
        });
    return contactos;
  }
}
