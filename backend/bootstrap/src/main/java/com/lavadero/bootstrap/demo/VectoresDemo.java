package com.lavadero.bootstrap.demo;

import com.lavadero.assistant.application.usecase.RevectorizarConocimientoUseCase;
import com.lavadero.messaging.ActividadReciente;
import com.lavadero.shared.security.TenantContext;
import java.time.Clock;
import java.time.Instant;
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
  private final ActividadReciente actividad;
  private final Clock reloj;
  private final List<String> slugs;
  private volatile Instant ultimaRevision;

  public VectoresDemo(
      JdbcTemplate jdbc,
      RevectorizarConocimientoUseCase revectorizar,
      ActividadReciente actividad,
      Clock reloj,
      @Value("${lavadero.demo.slug:demo}") String slug,
      @Value("${lavadero.demo.barberia.slug:demo-barberia}") String slugBarberia) {
    this.jdbc = jdbc;
    this.revectorizar = revectorizar;
    this.actividad = actividad;
    this.reloj = reloj;
    this.slugs = List.of(slug, slugBarberia);
  }

  @Scheduled(initialDelayString = "PT2M", fixedDelayString = "${lavadero.demo.revision:PT30M}")
  public void completar() {
    // Sin visitas desde la última pasada no hay textos nuevos y consultar despertaría la base.
    if (ultimaRevision != null && !actividad.huboDesde(ultimaRevision)) {
      return;
    }
    Instant ahora = reloj.instant();
    boolean completa = true;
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
        completa = false;
      } finally {
        TenantContext.clear();
      }
    }
    ultimaRevision = completa ? ahora : null;
  }
}
