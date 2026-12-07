package com.lavadero.scheduling.application.usecase;

import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Lo común de los endpoints públicos por slug (specs 020 y 026): sin sesión nadie fijó el tenant,
 * así que se fija el del negocio mientras duran las lecturas (la RLS de siempre filtra) y al
 * terminar se deja el contexto como estaba, también si una lectura falla.
 */
final class NegocioPublico {

  /** Mismo formato que los slugs que se crean: no se consulta la base con basura. */
  private static final Pattern SLUG = Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?");

  private NegocioPublico() {}

  static void exigirSlugValido(String slug) {
    if (slug == null || !SLUG.matcher(slug).matches()) {
      throw NotFoundException.de("Negocio", slug);
    }
  }

  static <T> T conTenant(UUID tenantId, Supplier<T> lecturas) {
    Optional<UUID> anterior = TenantContext.get();
    TenantContext.set(tenantId);
    try {
      return lecturas.get();
    } finally {
      anterior.ifPresentOrElse(TenantContext::set, TenantContext::clear);
    }
  }
}
