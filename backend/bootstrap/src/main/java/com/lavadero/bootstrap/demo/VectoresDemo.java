package com.lavadero.bootstrap.demo;

import com.lavadero.assistant.application.usecase.RevectorizarConocimientoUseCase;
import com.lavadero.shared.security.TenantContext;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Completa los vectores de la base de conocimiento de los demos (spec 029). Si el servicio de
 * embeddings está apagado no hace nada y la búsqueda del demo sigue por texto.
 */
@Component
@Profile("demo")
@ConditionalOnProperty(prefix = "lavadero.demo", name = "refresco-habilitado", havingValue = "true")
public class VectoresDemo {

  private static final Logger LOG = LoggerFactory.getLogger(VectoresDemo.class);

  private final JdbcTemplate jdbc;
  private final RevectorizarConocimientoUseCase revectorizar;
  private final List<String> slugs;

  public VectoresDemo(
      JdbcTemplate jdbc,
      RevectorizarConocimientoUseCase revectorizar,
      @Value("${lavadero.demo.slug:demo}") String slug,
      @Value("${lavadero.demo.barberia.slug:demo-barberia}") String slugBarberia) {
    this.jdbc = jdbc;
    this.revectorizar = revectorizar;
    this.slugs = List.of(slug, slugBarberia);
  }

  @Scheduled(initialDelayString = "PT2M", fixedDelayString = "${lavadero.demo.revision:PT30M}")
  public void completar() {
    for (String slug : slugs) {
      List<UUID> ids = jdbc.queryForList("select id from tenant where slug = ?", UUID.class, slug);
      if (ids.isEmpty()) {
        continue;
      }
      TenantContext.set(ids.get(0));
      try {
        int completados = revectorizar.execute(null);
        if (completados > 0) {
          LOG.info("Demo '{}': {} fragmentos con vector", slug, completados);
        }
      } catch (RuntimeException e) {
        LOG.warn("Demo '{}': no se pudieron completar los vectores", slug, e);
      } finally {
        TenantContext.clear();
      }
    }
  }
}
